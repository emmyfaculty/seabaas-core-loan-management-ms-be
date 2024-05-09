package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.ApplicationStageCountDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.RequestDashboardSummaryDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.model.criteriaquery.ApplicationStageCountCriteria;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import com.bazaratech.seabaas.util.ModelMapperUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.common.base.Strings;
import com.google.gson.Gson;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class DashboardFilterService {
    private final LoanRepository loanRepository;
    private final SystemEventsAuditService systemEventsAuditService;
    private final LoanActivityRepository loanActivityRepository;
    private final static String START_OF_DAY_DATE_FORMAT= "yyyy-MM-dd 00:00:00.0000";
    private final static String END_OF_DAY_DATE_FORMAT= "yyyy-MM-dd HH:mm:ss.SSSS";
    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    private final ApplicationStageCountCriteria applicationStageCountCriteria;
    LocalDateTime startTime = LocalDateTime.now();

    public DashboardFilterService(LoanRepository loanRepository, SystemEventsAuditService systemEventsAuditService,
                                  LoanActivityRepository loanActivityRepository, SystemsAuditUtil systemsAuditUtil,
                                  AuditLogPublisherService auditLogPublisherService, ApplicationStageCountCriteria applicationStageCountCriteria) {
        this.loanRepository = loanRepository;
        this.systemEventsAuditService = systemEventsAuditService;
        this.loanActivityRepository = loanActivityRepository;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.applicationStageCountCriteria = applicationStageCountCriteria;
    }

    public static LoanDto fromEntity(LoanModel loanModel) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanModel, LoanDto.class);
    }

    /**
     * Extracts the date part from the date String input provided
     * @param dateString
     * @return
     */
    private static LocalDate extractDatePartFromString(String dateString) {

        OffsetDateTime offsetDateTime = OffsetDateTime.parse(dateString);
        return offsetDateTime.toLocalDate();
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansByLastUpdatedOn(String startDate, String endDate, Pageable pageable
            , RequestBodyWrapperDto request, HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {
         startTime = LocalDateTime.now();
        Timestamp fromDate = getFormattedDate(extractDatePartFromString(startDate).atStartOfDay(), START_OF_DAY_DATE_FORMAT);
        LocalDateTime endDateLocalDateTime = LocalDateTime.of(extractDatePartFromString(endDate), LocalTime.MAX); // This formats the date to 2024-04-08 23:59:0000 (sets it to midnight)
        Timestamp toDate = getFormattedDate(endDateLocalDateTime, END_OF_DAY_DATE_FORMAT);

        Page<LoanResponseBodyDto> loans = loanRepository.findAllByLastModifiedDateBetweenAndRequestStatusOrderByDateCreatedDesc(fromDate, toDate, RequestStatusEnum.ACTIVE, pageable)
                .map(model -> {

                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),""
                            ,startTime,"dashboard-filter");
                    //log.info("DashboardFilterService | getAllLoansByLastUpdatedOn | AuditLog Response: {}", new Gson().toJson(responseDto));
                    recordSystemsAuditEvent(request, "getAllLoansByLastUpdatedOn", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    private ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

    @Async
    protected void recordSystemsAuditEvent(RequestBodyWrapperDto request, String eventName, UUID loanId, LoanActivityState eventType, HttpServletRequest httpServletRequest) {
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(request.getPermission().getUser().getId());
        systemEventsAuditModel.setCreatedBy(request.getPermission().getUser().getUsername());
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());

        systemEventsAuditService.createEvent(systemEventsAuditModel);
    }

    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }

    @Async
    protected void logLoanActivities(LoanModel loan, LoanActivityState state, String method) {
        LoanActivityModel loanActivityModel = new LoanActivityModel();
        loanActivityModel.setCreatedBy(loan.getCreatedBy());
        loanActivityModel.setLoanId(loan.getLoanId());
        loanActivityModel.setDateCreated(getCurrentTimestamp());
        loanActivityModel.setAction(state); //The state depends on the loan approval level
        loanActivityModel.setCreatedById(loan.getCreatedById());
        loanActivityModel.setCommentText(method);
        loanActivityModel.setTenantId(loan.getTenantId());

        loanActivityRepository.save(loanActivityModel);

    }

    public LoanDto convertModelToDto(LoanModel loanModel) {
        return fromEntity(loanModel);
    }

    // Method to convert LoanDto to LoanModel entity
    public LoanModel toEntity(LoanDto loanDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanDto, LoanModel.class);
    }

    public ResponseBodyWrapperDto<RequestDashboardSummaryDto> getRequestDashboardSummary(RequestBodyWrapperDto request, HttpServletRequest httpServletRequest
            , UserProfileDto userProfile, String token, ApprovalByEnum sentTo, InitiatedByEnum initiatedBy, String branch) {
        startTime = LocalDateTime.now();
        RequestDashboardSummaryDto requestDashboardSummaryDto = new RequestDashboardSummaryDto();
        long totalCount = 0;
       //Run fetch and calculation operation on DB level
        List<ApplicationStageCountDto> applicationStageCountDtos = retrieveApplicationStageCountDtos(sentTo,initiatedBy, userProfile.getId(), branch, true, null);

        for (ApplicationStageCountDto applicationStageCountDto: applicationStageCountDtos) {
            if (applicationStageCountDto.getApplicationStage() != null) {
                switch (applicationStageCountDto.getApplicationStage()) {
                    case APPROVED :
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
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),""
                ,startTime,"dashboard-filter-request-summary");
        //log.info("DashboardFilterService | getRequestDashboardSummary | AuditLog Response: {}", new Gson().toJson(responseDto));
        recordSystemsAuditEvent(request, "fetchRequestLoanApplicationStageSummary", null, LoanActivityState.RETRIEVE, httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), requestDashboardSummaryDto);
    }

    private List<ApplicationStageCountDto> retrieveApplicationStageCountDtos(ApprovalByEnum sentToOrApprovedBy, InitiatedByEnum initiatedByOrCreatedBy,
                                                                             UUID userId, String branch, Boolean isLoanRequest, Boolean isLoanRecord) {

        if (initiatedByOrCreatedBy != null) {
            switch (initiatedByOrCreatedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByApplicationStage(userId, null, null,
                            isLoanRequest, isLoanRecord);

                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, null, branch,
                            isLoanRequest, isLoanRecord);

                case SYSTEM_WIDE:
                    break;
            }
        }

        // Apply filtering logic based on sentTo
        if (sentToOrApprovedBy != null) {
            switch (sentToOrApprovedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, userId, null,
                            isLoanRequest, isLoanRecord);
                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, null, branch,
                            isLoanRequest, isLoanRecord);

                case SYSTEM_WIDE:
                    break;
            }
        }

        return applicationStageCountCriteria.countAllByApplicationStage(null, null, null,
                isLoanRequest, isLoanRecord);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> cancelLoan(UUID loanId, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest
            , UserProfileDto userProfile, String token) {
        startTime = LocalDateTime.now();

        Optional<LoanModel> existingLoanOptional = loanRepository.findByLoanIdAndRequestStatusAndIsLoanRequestAndIsLoanRecordOrderByDateCreatedDesc(loanId, RequestStatusEnum.ACTIVE, false, false);
                //.orElseThrow(() -> new NotFoundException("Loan with loan id: " + loanId + " not found"));
        assert existingLoanOptional.isPresent();
        LoanModel existingLoan = existingLoanOptional.get();
        UserDto user = new UserDto();
        if (user.getUsername() == null && user.getEmail() != null)
            user.setUsername(user.getEmail());

        existingLoan.setRequestStatus(RequestStatusEnum.INACTIVE);
        existingLoan.setDeleteBy(request.getPermission().getUser().getUsername());
        existingLoan.setDeletedById(request.getPermission().getUser().getId());
        existingLoan.setDeletedDate(getCurrentTimestamp());
        existingLoan.setApplicationStage(LoanActivityState.CANCELLED);

        LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
        loanResponse.setLoan(null);
        loanResponse.setLoanAccount(null);
        loanResponse.setLoanId(null);

        loanRepository.save(existingLoan);

        //log loan activities
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest,
                new Gson().toJson(request),"",startTime,"cancel-loan");
        //log.info("DashboardFilterService | cancelLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
        logLoanActivities(existingLoan, LoanActivityState.CANCELLED, "Individual loan booking cancelled by +"+user.getUsername());
        recordSystemsAuditEvent(request, "cancelLoan", loanId, LoanActivityState.CANCELLED, httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    //FILTERING LOAN RECORDS
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansRecordsWithFilters(UUID userId, RequestBodyWrapperDto request, String username,
                                                                                           List<LoanFilterRecordStatus> loanStatus, List<String> productIds, String branch,
                                                                                           ApprovalByEnum approvedBy, InitiatedByEnum createdBy,
                                                                                           String startDate, String endDate,
                                                                                           Pageable pageable, HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {

        startTime = LocalDateTime.now();

        List<LoanActivityState> activityStates = retrieveLoanActivityStates(loanStatus);
        // Apply filters based on the provided parameters
        Page<LoanModel> loansPage = applyRecordFilters(userId, username, activityStates, productIds, branch, approvedBy, createdBy,startDate,endDate, pageable);

        // Convert entities to DTOs
        Page<LoanResponseBodyDto> loanDtoPage = loansPage.map(model -> {
            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(convertModelToDto(model));
            loanResponse.setLoanAccount(model.getLoanAccount());
            loanResponse.setLoanId(model.getLoanId());
            loanResponse.setLoanStatus(model.getApplicationStage());
            loanResponse.setProductName(model.getProductName());
            loanResponse.setUpdatedOn(model.getLastModifiedDate());
            loanResponse.setReviewedById(model.getReviewedById());

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest,
                    "","",startTime,"dashboard-loan-record-filters");
            //log.info("DashboardFilterService | retrieveLoanActivityStates | AuditLog Response: {}", new Gson().toJson(responseDto));
            recordSystemsAuditEvent(request, "getAllLoansRecordsWithFilters", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }


    private Page<LoanModel> applyRecordFilters(UUID userId, String username, List<LoanActivityState> loanStatuses,
                                               List<String> productIds, String branch, ApprovalByEnum approvedBy, InitiatedByEnum createdBy,
                                               String startDate, String endDate,
                                               Pageable pageable) {

        Specification<LoanModel> spec = Specification.where(null);

        Timestamp fromDate;
        Timestamp toDate;
        if (startDate != null && endDate != null){
            fromDate = getFormattedDate(extractDatePartFromString(startDate).atStartOfDay(), START_OF_DAY_DATE_FORMAT);
            LocalDateTime endDateLocalDateTime = LocalDateTime.of(extractDatePartFromString(endDate), LocalTime.MAX); // This formats the date to 2024-04-08 23:59:0000 (sets it to midnight)
            toDate = getFormattedDate(endDateLocalDateTime, END_OF_DAY_DATE_FORMAT);
        } else {
            toDate = null;
            fromDate = null;
        }
        // Apply filtering logic based on initiatedBy
        if (createdBy != null) {
            switch (createdBy) {
                case ME:
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("createdById"), userId)
                    );
                    break;
                case MY_TEAM:
                    if (branch != null) {
                        spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("reviewerBranch"), branch)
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
                            criteriaBuilder.equal(root.get("reviewedById"), userId)
                    );
                    break;
                case MY_TEAM:
                    if (branch != null) {
                        spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("reviewerBranch"), branch)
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

        if (fromDate != null && toDate != null){
            spec = spec.and((root, query, criteriaBuilder) -> {
                Predicate fromDatePredicate = criteriaBuilder.greaterThanOrEqualTo(root.get("lastModifiedDate"), fromDate);
                Predicate toDatePredicate = criteriaBuilder.lessThanOrEqualTo(root.get("lastModifiedDate"), toDate);
                return criteriaBuilder.and(fromDatePredicate, toDatePredicate);
            });
        }

        if (productIds != null && !productIds.isEmpty()){

            List<UUID> productIdList = productIds.stream()
                    .map(UUID::fromString).toList();
            spec = spec.and((root, query, criteriaBuilder) ->
                    root.get("productId").in(productIdList));
        }

        // Apply filtering logic based on loanStatus

        if (!loanStatuses.isEmpty()) {
            spec = spec.and((root, query, criteriaBuilder) ->
                    root.get("applicationStage").in(loanStatuses));
        }

        // Always filter for isLoanRecord = true
        spec = spec.and((root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("isLoanRecord"), true)
        );

        return loanRepository.findAll(spec, pageable);
    }

    //FILTERING LOAN REQUESTS
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoanRequestsWithFilters(UUID userId, RequestBodyWrapperDto request, String username
            ,List<LoanFilterRequestStatus> loanStatuses, String reviewers, String branch
            ,ApprovalByEnum sentTo, InitiatedByEnum initiatedBy,String startDate, String endDate
            ,Pageable pageable, HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {

        startTime = LocalDateTime.now();

        List<LoanActivityState> activityStates = retrieveLoanActivityStates(loanStatuses);
        // Apply filters based on the provided parameters
        Page<LoanModel> loansPage = applyFilters(userId, username, activityStates, reviewers, branch, sentTo, initiatedBy,startDate,endDate, pageable);

        // Convert entities to DTOs
        Page<LoanResponseBodyDto> loanDtoPage = loansPage.map(loanRequest -> {
            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(convertModelToDto(loanRequest));
            loanResponse.setLoanAccount(loanRequest.getLoanAccount());
            loanResponse.setLoanId(loanRequest.getLoanId());
            loanResponse.setLoanStatus(loanRequest.getApplicationStage());
            loanResponse.setProductName(loanRequest.getProductName());
            loanResponse.setUpdatedOn(loanRequest.getLastModifiedDate());
            loanResponse.setReviewedById(loanRequest.getReviewedById());

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest,
                    new Gson().toJson(request),"",startTime,"dashboard-loan-request-filter");
            //log.info("DashboardFilterService | getAllLoanRequestsWithFilters | AuditLog Response: {}", new Gson().toJson(responseDto));
            recordSystemsAuditEvent(request, "getAllLoanRequestsWithFilters", loanRequest.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    //loanStatus is a comma separated list of LoanActivityStates
    private <T> List<LoanActivityState> retrieveLoanActivityStates(List<T> loanStatuses) {
        startTime = LocalDateTime.now();
        List<LoanActivityState> loanActivityStates = new ArrayList<>();
        if (loanStatuses != null && !loanStatuses.isEmpty()) {


            for (T state : loanStatuses) {
                LoanActivityState activityState = null;
                if (state instanceof LoanFilterRequestStatus) {
                    activityState = getLoanRequestStatus().getOrDefault(state, null);

                }else if (state instanceof LoanFilterRecordStatus){
                    activityState = getLoanRecordStatus().getOrDefault(state, null);
                }

                if (activityState != null) {
                    loanActivityStates.add(activityState);
                }
            }
            return loanActivityStates;
        }
        return loanActivityStates;
    }

    private Page<LoanModel> applyFilters(UUID userId, String username, List<LoanActivityState> loanStatuses, String reviewers,
                                         String branch, ApprovalByEnum sentTo, InitiatedByEnum initiatedBy,
                                         String startDate, String endDate,
                                         Pageable pageable) {
        Specification<LoanModel> spec = Specification.where(null);
        Timestamp fromDate;
        Timestamp toDate;
        if (startDate != null && endDate != null){
            fromDate = getFormattedDate(extractDatePartFromString(startDate).atStartOfDay(), START_OF_DAY_DATE_FORMAT);

            LocalDateTime endDateLocalDateTime = LocalDateTime.of(extractDatePartFromString(endDate), LocalTime.MAX); // This formats the date to 2024-04-08 23:59:0000 (sets it to midnight)
            toDate = getFormattedDate(endDateLocalDateTime, END_OF_DAY_DATE_FORMAT);
        } else {
            toDate = null;
            fromDate = null;
        }

        // Apply filtering logic based on initiatedBy
        if (initiatedBy != null) {
            switch (initiatedBy) {
                case ME:
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("createdById"), userId)
                    );
                    break;
                case MY_TEAM:
                    if (branch != null) {
                        spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("reviewerBranch"), branch)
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
                            criteriaBuilder.equal(root.get("reviewedById"), userId)
                    );
                    break;
                case MY_TEAM:
                    if (branch != null) {
                        spec = spec.and((root, query, criteriaBuilder) ->
                                criteriaBuilder.equal(root.get("reviewerBranch"), branch)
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

        if (fromDate != null && toDate != null){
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
        spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRequest"), true));

        return loanRepository.findAll(spec, pageable);
    }

    private Timestamp getFormattedDate(LocalDateTime startDate, String pattern) {
        Timestamp fromDate;
        String formattedFromDate = startDate.format(DateTimeFormatter.ofPattern(pattern));
        fromDate = Timestamp.valueOf(formattedFromDate);
        return fromDate;
    }


    public Map<LoanFilterRequestStatus, LoanActivityState> getLoanRequestStatus() {
        Map<LoanFilterRequestStatus, LoanActivityState> loanStageStatus = new HashMap<>();

        loanStageStatus.put(LoanFilterRequestStatus.DRAFT, LoanActivityState.DRAFT);
        loanStageStatus.put(LoanFilterRequestStatus.APPROVED, LoanActivityState.APPROVED);
        loanStageStatus.put(LoanFilterRequestStatus.IN_ISSUE, LoanActivityState.IN_ISSUE);
        loanStageStatus.put(LoanFilterRequestStatus.IN_REVIEW, LoanActivityState.IN_REVIEW);

        return loanStageStatus;
    }

    public Map<LoanFilterRecordStatus, LoanActivityState> getLoanRecordStatus() {
        Map<LoanFilterRecordStatus, LoanActivityState> loanStageStatus = new HashMap<>();
        loanStageStatus.put(LoanFilterRecordStatus.CLOSED, LoanActivityState.CLOSED);
        loanStageStatus.put(LoanFilterRecordStatus.PERFORMING, LoanActivityState.PERFORMING);
        loanStageStatus.put(LoanFilterRecordStatus.NON_PERFORMING, LoanActivityState.NON_PERFORMING);

        return loanStageStatus;
    }
}
