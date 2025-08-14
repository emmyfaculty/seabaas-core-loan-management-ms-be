package co.peerless.seabaas.util;

import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.ApplicationStageCountDto;
import co.peerless.seabaas.dto.PerformanceClassificationCountDto;
import co.peerless.seabaas.dto.response.LoanResponseBodyDto;
import co.peerless.seabaas.dto.response.RecordDashboardSummaryDto;
import co.peerless.seabaas.dto.response.RequestDashboardSummaryDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.ApprovalByEnum;
import co.peerless.seabaas.enums.InitiatedByEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.PerfomanceConfigurationEnum;
import co.peerless.seabaas.enums.RecordsBranchEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.enums.RequestsBranchEnum;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.interfaces.LoanModelInterface;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.criteriaquery.ApplicationStageCountCriteria;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import com.google.common.base.Strings;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.extractBranchCode;

@Slf4j
@Component
@RequiredArgsConstructor
public class DashboardFiltersCommonUtil {
    public final static String START_OF_DAY_DATE_FORMAT= "yyyy-MM-dd 00:00:00.0000";
    public final static String END_OF_DAY_DATE_FORMAT= "yyyy-MM-dd HH:mm:ss.SSSS";
    private final CommonUtil commonUtil;

    public static ResponseBodyWrapperDto<RecordDashboardSummaryDto> getRecordDashboardSummary(
            ApprovalByEnum sentTo,
            InitiatedByEnum initiatedBy,
            RecordsBranchEnum branch,
            boolean includeProductType,
            String productTypeName,
            SystemsAuditUtil systemsAuditUtil,
            AuditLogPublisherService auditLogPublisherService,
            ApplicationStageCountCriteria applicationStageCountCriteria) {
        LocalDateTime startTime = LocalDateTime.now();
        RecordDashboardSummaryDto recordDashboardSummaryDto = new RecordDashboardSummaryDto();
        long totalClosedCount = 0;

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<PerformanceClassificationCountDto> performingClassificationCountDtos = retrieveRecordPerformanceClassificationCountDtos(sentTo, initiatedBy, userProfile, branch, null, true, productTypeName, applicationStageCountCriteria);
        List<ApplicationStageCountDto> applicationStageCountDtos = retrieveRecordApplicationStageCountDtos(sentTo, initiatedBy, userProfile, branch, null, true, productTypeName, applicationStageCountCriteria);

        for (ApplicationStageCountDto applicationStageCountDto : applicationStageCountDtos) {
            if (applicationStageCountDto.getApplicationStage() != null) {
                switch (applicationStageCountDto.getApplicationStage()) {
                    case APPROVED:
                        recordDashboardSummaryDto.setApproved(applicationStageCountDto.getCount());
                        totalClosedCount += applicationStageCountDto.getCount();
                        break;

                    case CLOSED:
                        recordDashboardSummaryDto.setClosed(applicationStageCountDto.getCount());
                        totalClosedCount += applicationStageCountDto.getCount();
                        break;
                }
            }
        }
        long totalCount = 0;
        for (PerformanceClassificationCountDto performanceClassificationCountDto: performingClassificationCountDtos){
            if (performanceClassificationCountDto.getPerformanceClassification() != null){
                switch (performanceClassificationCountDto.getPerformanceClassification()){
                    case Performing:
                        recordDashboardSummaryDto.setPerforming(performanceClassificationCountDto.getCount());
                        totalCount += performanceClassificationCountDto.getCount();
                        break;
                    case NonPerforming:
                        recordDashboardSummaryDto.setNonPerforming(performanceClassificationCountDto.getCount());
                        totalCount += performanceClassificationCountDto.getCount();
                        break;
                    case Overdraft:
                        recordDashboardSummaryDto.setOverdraft(performanceClassificationCountDto.getCount());
                        totalCount += performanceClassificationCountDto.getCount();
                        break;
                    case Closed:
                        recordDashboardSummaryDto.setClosed(performanceClassificationCountDto.getCount());
                        totalClosedCount += performanceClassificationCountDto.getCount();
                        break;
                }
            }
        }
        recordDashboardSummaryDto.setAll(totalCount + totalClosedCount);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "",
                startTime, "dashboard-filter-record-summary", "", null, "", "", httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), recordDashboardSummaryDto);
    }

    private static List<PerformanceClassificationCountDto> retrieveRecordPerformanceClassificationCountDtos(ApprovalByEnum sentToOrApprovedBy,
                                                                                          InitiatedByEnum initiatedByOrCreatedBy,
                                                                                          UserProfileDto userProfile,
                                                                                          RecordsBranchEnum branch,
                                                                                          Boolean isLoanRequest,
                                                                                          Boolean isLoanRecord,
                                                                                          String PRODUCT_TYPE_NAME, ApplicationStageCountCriteria applicationStageCountCriteria) {
        String filterBranch;
        if (branch != null && (branch.equals(RecordsBranchEnum.INITIATED_BY_MY_BRANCH) || branch.equals(RecordsBranchEnum.REVIEWED_BY_MY_BRANCH))){
            if (userProfile.getBranch_code() != null  && userProfile.getBranch_code().size() > 0)
                filterBranch = extractBranchCode(userProfile.getBranch_code().get(0));
            else {
                filterBranch = "HQ";
            }
        }else{
            filterBranch = null;
        }

        if (initiatedByOrCreatedBy != null) {
            switch (initiatedByOrCreatedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByPerformanceClassification(userProfile.getId(), null, null,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByPerformanceClassification(null, null, filterBranch,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

                case SYSTEM_WIDE:
                    break;
            }
        }

        // Apply filtering logic based on sentTo
        if (sentToOrApprovedBy != null) {
            switch (sentToOrApprovedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByPerformanceClassification(null, userProfile.getId(), null,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByPerformanceClassification(null, null, filterBranch,
                            isLoanRequest, isLoanRecord,PRODUCT_TYPE_NAME);

                case SYSTEM_WIDE:
                    break;
            }
        }

        if (branch!= null && branch.equals(RecordsBranchEnum.INITIATED_BY_MY_BRANCH) && filterBranch != null){
            return applicationStageCountCriteria.countAllByPerformanceClassificationAndInitiatorBranch(null, null, filterBranch,
                    isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
        }
        else if (branch != null && branch.equals(RecordsBranchEnum.REVIEWED_BY_MY_BRANCH) && filterBranch != null){
            return applicationStageCountCriteria.countAllByPerformanceClassificationAndInitiatorBranch(null, null, filterBranch,
                    isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
        }

        return applicationStageCountCriteria.countAllByPerformanceClassificationAndInitiatorBranch(null, null, null,
                isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

    }

    private static List<ApplicationStageCountDto> retrieveRecordApplicationStageCountDtos(ApprovalByEnum sentToOrApprovedBy,
                                                                                          InitiatedByEnum initiatedByOrCreatedBy,
                                                                                          UserProfileDto userProfile,
                                                                                          RecordsBranchEnum branch,
                                                                                          Boolean isLoanRequest,
                                                                                          Boolean isLoanRecord,
                                                                                          String PRODUCT_TYPE_NAME, ApplicationStageCountCriteria applicationStageCountCriteria) {
        String filterBranch;
        if (branch != null && (branch.equals(RecordsBranchEnum.INITIATED_BY_MY_BRANCH) || branch.equals(RecordsBranchEnum.REVIEWED_BY_MY_BRANCH))){
            if (userProfile.getBranch_code() != null  && userProfile.getBranch_code().size() > 0)
                filterBranch = extractBranchCode(userProfile.getBranch_code().get(0));
            else {
                filterBranch = "HQ";
            }
        }else{
            filterBranch = null;
        }

        if (initiatedByOrCreatedBy != null) {
            switch (initiatedByOrCreatedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByApplicationStage(userProfile.getId(), null, null,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, null, filterBranch,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

                case SYSTEM_WIDE:
                    break;
            }
        }

        // Apply filtering logic based on sentTo
        if (sentToOrApprovedBy != null) {
            switch (sentToOrApprovedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, userProfile.getId(), null,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, null, filterBranch,
                            isLoanRequest, isLoanRecord,PRODUCT_TYPE_NAME);

                case SYSTEM_WIDE:
                    break;
            }
        }

        if (branch!= null && branch.equals(RecordsBranchEnum.INITIATED_BY_MY_BRANCH) && filterBranch != null){
            return applicationStageCountCriteria.countAllByApplicationStageAndInitiatorBranch(null, null, filterBranch,
                    isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
        }
        else if (branch != null && branch.equals(RecordsBranchEnum.REVIEWED_BY_MY_BRANCH) && filterBranch != null){
            return applicationStageCountCriteria.countAllByApplicationStage(null, null, filterBranch,
                    isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
        }

        return applicationStageCountCriteria.countAllByApplicationStage(null, null, null,
                isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

    }
    private static List<ApplicationStageCountDto> retrieveRequestApplicationStageCountDtos(ApprovalByEnum sentToOrApprovedBy,
                                                                                    InitiatedByEnum initiatedByOrCreatedBy,
                                                                                           RequestsBranchEnum branch,
                                                                                    Boolean isLoanRequest,
                                                                                    Boolean isLoanRecord,
                                                                                    String PRODUCT_TYPE_NAME, ApplicationStageCountCriteria applicationStageCountCriteria) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String filterBranch;
        if (branch != null && (branch.equals(RequestsBranchEnum.INITIATED_BY_MY_BRANCH))){
            if (userProfile.getBranch_code() != null  && userProfile.getBranch_code().size() > 0)
                filterBranch = extractBranchCode(userProfile.getBranch_code().get(0));
            else {
                filterBranch = "HQ";
            }
        }else{
            filterBranch = null;
        }


        log.info("BRANCH: {} | PRODUCT_TYPE_NAME: {}", filterBranch,PRODUCT_TYPE_NAME);

        if (branch!= null && branch.equals(RequestsBranchEnum.INITIATED_BY_MY_BRANCH) && filterBranch != null){
            log.info("INITIATED_BY_MY_BRANCH: {}", filterBranch);
            return applicationStageCountCriteria.countAllByApplicationStageAndInitiatorBranch(userProfile.getId(), null, filterBranch,
                    isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
        }
        /*
        else if (branch != null && branch.equals(RecordsBranchEnum.REVIEWED_BY_MY_BRANCH) && filterBranch != null){
            log.info("REVIEWED_BY_MY_BRANCH: {}", filterBranch);
            return applicationStageCountCriteria.countAllByApplicationStage(userProfile.getId(), null, filterBranch,
                    isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
        }

         */

        if (initiatedByOrCreatedBy != null) {
            switch (initiatedByOrCreatedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByApplicationStage(userProfile.getId(), null, null,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, null, filterBranch,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

                case SYSTEM_WIDE:
                    break;
            }
        }

        // Apply filtering logic based on sentTo
        if (sentToOrApprovedBy != null) {
            switch (sentToOrApprovedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, userProfile.getId(), null,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, null, filterBranch,
                            isLoanRequest, isLoanRecord,PRODUCT_TYPE_NAME);

                case SYSTEM_WIDE:
                    break;
            }
        }

        return applicationStageCountCriteria.countAllByApplicationStage(null, null, null,
                isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

    }

    public static ResponseBodyWrapperDto<RequestDashboardSummaryDto> getRequestDashboardSummary(
            ApprovalByEnum sentTo,
            InitiatedByEnum initiatedBy,
            RequestsBranchEnum branch,
            boolean includeProductType,
            String productTypeName,
            SystemsAuditUtil systemsAuditUtil,
            AuditLogPublisherService auditLogPublisherService,
            ApplicationStageCountCriteria applicationStageCountCriteria
    ) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LocalDateTime startTime = LocalDateTime.now();
        RequestDashboardSummaryDto requestDashboardSummaryDto = new RequestDashboardSummaryDto();
        long totalCount = 0;

        List<ApplicationStageCountDto> applicationStageCountDtos = retrieveRequestApplicationStageCountDtos(sentTo, initiatedBy, branch, true, null, productTypeName, applicationStageCountCriteria);

        for (ApplicationStageCountDto applicationStageCountDto : applicationStageCountDtos) {
            if (applicationStageCountDto.getApplicationStage() != null) {
                switch (applicationStageCountDto.getApplicationStage()) {
                    case APPROVED:
                        requestDashboardSummaryDto.setApproved(applicationStageCountDto.getCount());
                        totalCount += applicationStageCountDto.getCount();
                        break;
                    case IN_REVIEW:
                        requestDashboardSummaryDto.setInReview(applicationStageCountDto.getCount());
                        totalCount += applicationStageCountDto.getCount();
                        break;
                    case IN_ISSUE:
                        requestDashboardSummaryDto.setInIssue(applicationStageCountDto.getCount());
                        totalCount += applicationStageCountDto.getCount();
                        break;
                    case DRAFT:
                        requestDashboardSummaryDto.setDraft(applicationStageCountDto.getCount());
                        totalCount += applicationStageCountDto.getCount();
                        break;
                }
            }
        }
        requestDashboardSummaryDto.setAll(totalCount);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "",
                startTime, "dashboard-filter-request-summary", "", null, "", "", httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), requestDashboardSummaryDto);
    }


    public <T extends LoanModelInterface> ResponseBodyWrapperDto<LoanResponseBodyDto> cancelLoan(
            UUID loanId,
            JpaRepository<T, UUID> loanRepository,
            SystemsAuditUtil systemsAuditUtil,
            AuditLogPublisherService auditLogPublisherService,LoanActivityRepository loanActivityRepository
    ) {
        LocalDateTime startTime = LocalDateTime.now();
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Optional<T> existingLoanOptional = loanRepository.findById(loanId);
        //.orElseThrow(() -> new NotFoundException("Loan with loan id: " + loanId + " not found"));
        if(existingLoanOptional.isPresent()) {
            T existingLoan = existingLoanOptional.get();

            existingLoan.setRequestStatus(RequestStatusEnum.INACTIVE);
            existingLoan.setDeleteBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            existingLoan.setDeletedById(userProfile.getId());
            existingLoan.setDeletedDate(new Timestamp(System.currentTimeMillis()));
            existingLoan.setApplicationStage(LoanActivityState.CANCELLED);

            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(null);
            loanResponse.setLoanAccount(null);
            loanResponse.setLoanId(null);
            loanRepository.save(existingLoan);
            // log loan activities
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "Cancel loan", "",
                    "", "", existingLoan.getLoanAccount(), existingLoan.getPrincipal().toString(),
                    existingLoan.getProductName(), "", existingLoan.getAcctNo(), httpServletRequest);
            commonUtil.logLoanActivities(existingLoan.getLoanId(), "CANCELLED", "Individual loan booking cancelled by " +
                    String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()), userProfile, "", loanActivityRepository);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
        }else {
            throw new NotFoundException("Loan with requestId '"+loanId+"' not found.");
        }
    }

    public static Page<LoanModel> applyLoanRecordFilters(List<PerfomanceConfigurationEnum> loanStatuses,
                                                         List<String> productIds, RecordsBranchEnum branch, ApprovalByEnum approvedBy, InitiatedByEnum createdBy,
                                                         String startDate, String endDate,
                                                         String PRODUCT_TYPE_NAME, String acctOrLoanAcctNo, Pageable pageable, LoanRepository loanRepository) {

        Specification<LoanModel> spec = Specification.where(null);
        String filterBranch;
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        spec = spec.and((root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("isPlacement"), false)
        );

        if(StringUtils.isNotBlank(acctOrLoanAcctNo)) {
            spec = spec.and((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("acctNo"), acctOrLoanAcctNo)
            );

            spec = spec.or((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("loanAccount"), acctOrLoanAcctNo)
            );

            spec = spec.or((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("customerName"), acctOrLoanAcctNo)
            );
        } else {

            if (branch != null && branch.equals(RecordsBranchEnum.REVIEWED_BY_MY_BRANCH) || branch != null && branch.equals(RecordsBranchEnum.INITIATED_BY_MY_BRANCH)) {
                if (userProfile.getBranch_code() != null && userProfile.getBranch_code().size() > 0)
                    filterBranch = extractBranchCode(userProfile.getBranch_code().get(0));
                else {
                    filterBranch = "HQ";
                }
            } else {
                filterBranch = null;
            }

            Timestamp fromDate;
            Timestamp toDate;
            if (startDate != null && endDate != null) {
                fromDate = getFormattedDate(extractDatePartFromString(startDate).atStartOfDay(), START_OF_DAY_DATE_FORMAT);
                LocalDateTime endDateLocalDateTime = LocalDateTime.of(extractDatePartFromString(endDate), LocalTime.MAX); // This formats the date to 2024-04-08 23:59:0000 (sets it to midnight)
                toDate = getFormattedDate(endDateLocalDateTime, END_OF_DAY_DATE_FORMAT);
            } else {
                toDate = null;
                fromDate = null;
            }
            if (branch != null) {
                if (branch.equals(RecordsBranchEnum.REVIEWED_BY_MY_BRANCH))
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("reviewerBranch"), filterBranch));
                else if (branch.equals(RecordsBranchEnum.INITIATED_BY_MY_BRANCH)) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("initiatorBranch"), filterBranch));
                }

            }
            // Apply filtering logic based on initiatedBy
            if (createdBy != null) {
                switch (createdBy) {
                    case ME:
                        spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("createdById"), userProfile.getId())
                        );
                        break;
                    case MY_TEAM:
                        if (filterBranch != null) {
                            spec = spec.and((root, query, criteriaBuilder) ->
                                    criteriaBuilder.equal(root.get("reviewerBranch"), filterBranch)
                            );
                        }
                        break;
                    case SYSTEM_WIDE:
                        break;
                }
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
            }

            if (approvedBy != null) {
                switch (approvedBy) {
                    case ME:
                        spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("reviewedById"), userProfile.getId())
                        );
                        break;
                    case MY_TEAM:
                        if (filterBranch != null) {
                            spec = spec.and((root, query, criteriaBuilder) ->
                                    criteriaBuilder.equal(root.get("reviewerBranch"), filterBranch)
                            );
                        }
                        break;
                    case SYSTEM_WIDE:
                        break;
                }
                // Common criteria for all sentTo cases
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
            }

            if (fromDate != null && toDate != null) {
                spec = spec.and((root, query, criteriaBuilder) -> {
                    Predicate fromDatePredicate = criteriaBuilder.greaterThanOrEqualTo(root.get("lastModifiedDate"), fromDate);
                    Predicate toDatePredicate = criteriaBuilder.lessThanOrEqualTo(root.get("lastModifiedDate"), toDate);
                    return criteriaBuilder.and(fromDatePredicate, toDatePredicate);
                });
            }

            if (productIds != null && !productIds.isEmpty()) {

                List<UUID> productIdList = productIds.stream()
                        .map(UUID::fromString).toList();
                spec = spec.and((root, query, criteriaBuilder) ->
                        root.get("productId").in(productIdList));
            }

            // Apply filtering logic based on loanStatus

            spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("applicationStage"), PerfomanceConfigurationEnum.Closed));

            spec = spec.and((root, query, criteriaBuilder) -> criteriaBuilder.isNull(root.get("performanceCategoryGroup")));

            spec = spec.and(((root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("loanTypeName"), PRODUCT_TYPE_NAME)));
            // Always filter for isLoanRecord = true
            spec = spec.and((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("isLoanRecord"), true)
            );
        }


        spec = spec.and((root, query, criteriaBuilder) -> {
            query.orderBy(criteriaBuilder.desc(root.get("lastModifiedDate")));

            return null;
        });

        return loanRepository.findAll(spec, pageable);
    }

    public static Page<LoanModel> applyLoanRecordFiltersOnPerformanceClassification(List<PerfomanceConfigurationEnum> loanStatuses,
                                                                                    List<String> productIds, RecordsBranchEnum branch, ApprovalByEnum approvedBy, InitiatedByEnum createdBy,
                                                                                    String startDate, String endDate,
                                                                                    String PRODUCT_TYPE_NAME, String acctOrLoanAcctNo, Pageable pageable, LoanRepository loanRepository) {

        Specification<LoanModel> spec = Specification.where(null);
        String filterBranch;
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        spec = spec.and((root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("isPlacement"), false)
        );

        if(StringUtils.isNotBlank(acctOrLoanAcctNo)) {
            spec = spec.and((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("acctNo"), acctOrLoanAcctNo)
            );

            spec = spec.or((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("loanAccount"), acctOrLoanAcctNo)
            );

            spec = spec.or((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("customerName"), acctOrLoanAcctNo)
            );
        } else {

            if (branch != null && branch.equals(RecordsBranchEnum.REVIEWED_BY_MY_BRANCH) || branch != null && branch.equals(RecordsBranchEnum.INITIATED_BY_MY_BRANCH)) {
                if (userProfile.getBranch_code() != null && userProfile.getBranch_code().size() > 0)
                    filterBranch = extractBranchCode(userProfile.getBranch_code().get(0));
                else {
                    filterBranch = "HQ";
                }
            } else {
                filterBranch = null;
            }

            Timestamp fromDate;
            Timestamp toDate;
            if (startDate != null && endDate != null) {
                fromDate = getFormattedDate(extractDatePartFromString(startDate).atStartOfDay(), START_OF_DAY_DATE_FORMAT);
                LocalDateTime endDateLocalDateTime = LocalDateTime.of(extractDatePartFromString(endDate), LocalTime.MAX); // This formats the date to 2024-04-08 23:59:0000 (sets it to midnight)
                toDate = getFormattedDate(endDateLocalDateTime, END_OF_DAY_DATE_FORMAT);
            } else {
                toDate = null;
                fromDate = null;
            }
            if (branch != null) {
                if (branch.equals(RecordsBranchEnum.REVIEWED_BY_MY_BRANCH))
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("reviewerBranch"), filterBranch));
                else if (branch.equals(RecordsBranchEnum.INITIATED_BY_MY_BRANCH)) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("initiatorBranch"), filterBranch));
                }

            }

            // Apply filtering logic based on initiatedBy
            if (createdBy != null) {
                switch (createdBy) {
                    case ME:
                        spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("createdById"), userProfile.getId())
                        );
                        break;
                    case MY_TEAM:
                        if (filterBranch != null) {
                            spec = spec.and((root, query, criteriaBuilder) ->
                                    criteriaBuilder.equal(root.get("reviewerBranch"), filterBranch)
                            );
                        }
                        break;
                    case SYSTEM_WIDE:
                        break;
                }
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
            }

            if (approvedBy != null) {
                switch (approvedBy) {
                    case ME:
                        spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("reviewedById"), userProfile.getId())
                        );
                        break;
                    case MY_TEAM:
                        if (filterBranch != null) {
                            spec = spec.and((root, query, criteriaBuilder) ->
                                    criteriaBuilder.equal(root.get("reviewerBranch"), filterBranch)
                            );
                        }
                        break;
                    case SYSTEM_WIDE:
                        break;
                }
                // Common criteria for all sentTo cases
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
            }

            if (fromDate != null && toDate != null) {
                spec = spec.and((root, query, criteriaBuilder) -> {
                    Predicate fromDatePredicate = criteriaBuilder.greaterThanOrEqualTo(root.get("lastModifiedDate"), fromDate);
                    Predicate toDatePredicate = criteriaBuilder.lessThanOrEqualTo(root.get("lastModifiedDate"), toDate);
                    return criteriaBuilder.and(fromDatePredicate, toDatePredicate);
                });
            }

            if (productIds != null && !productIds.isEmpty()) {

                List<UUID> productIdList = productIds.stream()
                        .map(UUID::fromString).toList();
                spec = spec.and((root, query, criteriaBuilder) ->
                        root.get("productId").in(productIdList));
            }

            if (loanStatuses != null && !loanStatuses.isEmpty())
                spec = spec.and((root, query, criteriaBuilder) ->root.get("performanceCategoryGroup").in(loanStatuses));

            spec = spec.and(((root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("loanTypeName"), PRODUCT_TYPE_NAME)));
            // Always filter for isLoanRecord = true
            spec = spec.and((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("isLoanRecord"), true)
            );
        }

        spec = spec.and((root, query, criteriaBuilder) -> {
            query.orderBy(criteriaBuilder.desc(root.get("lastModifiedDate")));

            return null;
        });

        return loanRepository.findAll(spec, pageable);
    }

    public static Page<LoanRequestModel> applyFilters(List<LoanActivityState> loanStatuses, String reviewers,
                                                      RequestsBranchEnum branch, ApprovalByEnum sentTo, InitiatedByEnum initiatedBy,
                                                      String startDate, String endDate,
                                                      String PRODUCT_TYPE_NAME, String acctNo, Pageable pageable, LoanRequestRepository loanRequestRepository) {
        Specification<LoanRequestModel> spec = Specification.where(null);

        String filterBranch;
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        spec = spec.and((root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("isPlacement"), false)
        );
        //Account number search should out weigh all other parameters
        if(StringUtils.isNotBlank(acctNo)) {
            spec = spec.and((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("acctNo"), acctNo));

            spec = spec.or((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("loanAccount"), acctNo)
            );

            spec = spec.or((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("customerName"), acctNo)
            );
        } else {

            if (branch != null && branch.equals(RequestsBranchEnum.INITIATED_BY_MY_BRANCH)) {
                if (userProfile.getBranch_code() != null && userProfile.getBranch_code().size() > 0)
                    filterBranch = extractBranchCode(userProfile.getBranch_code().get(0));
                else {
                    filterBranch = "HQ";
                }
            } else {
                filterBranch = null;
            }

            Timestamp fromDate;
            Timestamp toDate;
            if (startDate != null && endDate != null) {
                fromDate = getFormattedDate(extractDatePartFromString(startDate).atStartOfDay(), START_OF_DAY_DATE_FORMAT);

                LocalDateTime endDateLocalDateTime = LocalDateTime.of(extractDatePartFromString(endDate), LocalTime.MAX); // This formats the date to 2024-04-08 23:59:0000 (sets it to midnight)
                toDate = getFormattedDate(endDateLocalDateTime, END_OF_DAY_DATE_FORMAT);
            } else {
                toDate = null;
                fromDate = null;
            }

            if (branch != null) {
                if (branch.equals(RequestsBranchEnum.INITIATED_BY_MY_BRANCH))
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("initiatorBranch"), filterBranch));

            }
            // Apply filtering logic based on initiatedBy
            if (initiatedBy != null) {
                switch (initiatedBy) {
                    case ME:
                        spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("createdById"), userProfile.getId())
                        );
                        break;
                    case MY_TEAM:
                        if (filterBranch != null) {
                            spec = spec.and((root, query, criteriaBuilder) ->
                                    criteriaBuilder.equal(root.get("initiatorBranch"), filterBranch)
                            );
                        }
                        break;
                    case SYSTEM_WIDE:
                        // No additional criteria for SYSTEM_WIDE
                        break;
                }
                // Common criteria for all initiatedBy cases
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRequest"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
            }

            // Apply filtering logic based on sentTo
            if (sentTo != null) {
                switch (sentTo) {
                    case ME:
                        spec = spec.and((root, query, criteriaBuilder) ->
                                {
                                    assert userProfile != null;
                                    return criteriaBuilder.equal(root.get("reviewedById"), userProfile.getId());
                                }
                        );
                        break;
                    case MY_TEAM:
                        if (filterBranch != null) {
                            spec = spec.and((root, query, criteriaBuilder) ->
                                    criteriaBuilder.equal(root.get("reviewerBranch"), filterBranch)
                            );
                        }
                        break;
                    case SYSTEM_WIDE:
                        // No additional criteria for SYSTEM_WIDE
                        break;
                }
                // Common criteria for all sentTo cases
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRequest"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
            }

            //Filter by list of reviewers
            List<UUID> arrayOfReviewers = !Strings.isNullOrEmpty(reviewers) ? Arrays.stream(reviewers.split(","))
                    .map(val -> UUID.fromString(val.trim())).collect(Collectors.toList()) : null;

            if (arrayOfReviewers != null) {
                spec = spec.and(((root, query, criteriaBuilder) ->
                        root.get("reviewedById").in(arrayOfReviewers)));
            }

            if (fromDate != null && toDate != null) {
                spec = spec.and((root, query, criteriaBuilder) -> {
                    Predicate fromDatePredicate = criteriaBuilder.greaterThanOrEqualTo(root.get("lastModifiedDate"), fromDate);
                    Predicate toDatePredicate = criteriaBuilder.lessThanOrEqualTo(root.get("lastModifiedDate"), toDate);
                    return criteriaBuilder.and(fromDatePredicate, toDatePredicate);
                });
            }
            // Apply filtering logic based on loanStatuses
            if (!loanStatuses.isEmpty()) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        root.get("applicationStage").in(loanStatuses));
            }


            spec = spec.and((root, query, criteriaBuilder) -> criteriaBuilder.or(
                    criteriaBuilder.equal(root.get("loanTypeName"), PRODUCT_TYPE_NAME),
                    criteriaBuilder.isNull(root.get("loanTypeName"))
            ));


            spec = spec.and((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("isLoanRequest"), true));
        }

        return loanRequestRepository.findAll(spec, pageable);
    }

    public static LocalDate extractDatePartFromString(String dateString) {

        OffsetDateTime offsetDateTime = OffsetDateTime.parse(dateString);
        return offsetDateTime.toLocalDate();
    }

    public static Timestamp getFormattedDate(LocalDateTime startDate, String pattern) {
        Timestamp fromDate;
        String formattedFromDate = startDate.format(DateTimeFormatter.ofPattern(pattern));
        fromDate = Timestamp.valueOf(formattedFromDate);
        return fromDate;
    }

    private static ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");
        return statusDto;
    }
}
