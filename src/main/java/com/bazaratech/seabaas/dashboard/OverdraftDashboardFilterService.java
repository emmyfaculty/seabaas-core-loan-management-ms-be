package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.RecordDashboardSummaryDto;
import com.bazaratech.seabaas.dto.response.RequestDashboardSummaryDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.ApprovalByEnum;
import com.bazaratech.seabaas.enums.PerfomanceConfigurationEnum;
import com.bazaratech.seabaas.enums.RequestsBranchEnum;
import com.bazaratech.seabaas.enums.InitiatedByEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanFilterRecordStatus;
import com.bazaratech.seabaas.enums.LoanFilterRequestStatus;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.enums.RecordsBranchEnum;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRequestModel;
import com.bazaratech.seabaas.model.criteriaquery.ApplicationStageCountCriteria;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.repository.LoanRequestRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.DashboardFiltersCommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.bazaratech.seabaas.util.DashboardFiltersCommonUtil.applyFilters;
import static com.bazaratech.seabaas.util.DashboardFiltersCommonUtil.applyLoanRecordFilters;
import static com.bazaratech.seabaas.util.DashboardFiltersCommonUtil.applyLoanRecordFiltersOnPerformanceClassification;

@Service
@Slf4j
@RequiredArgsConstructor
public class OverdraftDashboardFilterService {
    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanActivityRepository loanActivityRepository;
    private final static String START_OF_DAY_DATE_FORMAT= "yyyy-MM-dd 00:00:00.0000";
    private final static String END_OF_DAY_DATE_FORMAT= "yyyy-MM-dd HH:mm:ss.SSSS";
    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    private final ApplicationStageCountCriteria applicationStageCountCriteria;
    LocalDateTime startTime = LocalDateTime.now();
    private final String PRODUCT_TYPE_NAME = LoanTypesEnum.OVERDRAFT.name();
    List<String> LOAN_TYPES = List.of(LoanTypesEnum.OVERDRAFT.name());
    Map<String, String> changedFields = new HashMap<>();
    private final CommonUtil commonUtil;
    private final DashboardFiltersCommonUtil dashboardFiltersCommonUtil;

    /**
     * Extracts the date part from the date String input provided
     * @param dateString
     * @return
     */
    private static LocalDate extractDatePartFromString(String dateString) {

        OffsetDateTime offsetDateTime = OffsetDateTime.parse(dateString);
        return offsetDateTime.toLocalDate();
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansByLastUpdatedOn(String startDate, String endDate, Pageable pageable) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        startTime = LocalDateTime.now();
        Timestamp fromDate = getFormattedDate(extractDatePartFromString(startDate).atStartOfDay(), START_OF_DAY_DATE_FORMAT);
        LocalDateTime endDateLocalDateTime = LocalDateTime.of(extractDatePartFromString(endDate), LocalTime.MAX); // This formats the date to 2024-04-08 23:59:0000 (sets it to midnight)
        Timestamp toDate = getFormattedDate(endDateLocalDateTime, END_OF_DAY_DATE_FORMAT);

        Page<LoanResponseBodyDto> loans = loanRepository.findAllByLastModifiedDateBetweenAndRequestStatusAndLoanTypeNameInOrderByDateCreatedDesc(fromDate, toDate, RequestStatusEnum.ACTIVE, pageable,LOAN_TYPES)
                .map(model -> {
                    loanResponse = commonUtil.getLoanResponseBodyDto(model);
                    return loanResponse;
                });
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "",""
                ,startTime,"dashboard-filter", changedFields.toString(), null, "", "","","","","", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    private ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

    public ResponseBodyWrapperDto<RequestDashboardSummaryDto> getRequestDashboardSummary(ApprovalByEnum sentTo, InitiatedByEnum initiatedBy, RequestsBranchEnum branch) {
        return DashboardFiltersCommonUtil.getRequestDashboardSummary(sentTo, initiatedBy, branch, true, PRODUCT_TYPE_NAME, systemsAuditUtil, auditLogPublisherService, applicationStageCountCriteria);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> cancelLoan(UUID loanId) {
        return dashboardFiltersCommonUtil.cancelLoan(loanId,
                loanRequestRepository,
                systemsAuditUtil,
                auditLogPublisherService, loanActivityRepository);
    }

    //FILTERING LOAN RECORDS
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansRecordsWithFilters(List<LoanFilterRecordStatus> loanStatus, List<String> productIds, RecordsBranchEnum branch,
                                                                                           ApprovalByEnum approvedBy, InitiatedByEnum createdBy,
                                                                                           String startDate, String endDate,
                                                                                           String acctOrLoanAcctNo, Pageable pageable) {
        startTime = LocalDateTime.now();

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        //List<LoanActivityState> activityStates = retrieveLoanActivityStates(loanStatus);
        if (loanStatus == null){
            loanStatus =  new ArrayList<>();
            loanStatus.add(LoanFilterRecordStatus.PERFORMING);
            loanStatus.add(LoanFilterRecordStatus.NON_PERFORMING);
            loanStatus.add(LoanFilterRecordStatus.OVERDRAFT);
        }
        List<PerfomanceConfigurationEnum> activityStates = CommonUtil.convertEnum(loanStatus);
        // Apply filters based on the provided parameters
        Page<LoanModel> loansPage = null;
        if (loanStatus.contains(LoanFilterRecordStatus.CLOSED) || loanStatus.size() >= 3) {
            loansPage = applyRecordFilters(activityStates, productIds, branch, approvedBy, createdBy, startDate, endDate, acctOrLoanAcctNo, pageable);
        }
        Page<LoanModel> loansClassificationPage = applyLoanRecordFiltersOnClassification(activityStates, productIds, branch, approvedBy, createdBy,startDate,endDate, acctOrLoanAcctNo, pageable);
        // Combine the two lists into one
        List<LoanModel> combinedLoans = new ArrayList<>(loansPage != null? loansPage.getContent():new ArrayList<>());
        combinedLoans.addAll(loansClassificationPage.getContent());

        // Remove duplicates if necessary
        Set<LoanModel> uniqueLoans = new LinkedHashSet<>(combinedLoans);
        combinedLoans = new ArrayList<>(uniqueLoans);

// Create a new Page of LoanModel with combined results
        int start = Math.min((int) pageable.getOffset(), combinedLoans.size());
        int end = Math.min((start + pageable.getPageSize()), combinedLoans.size());
        Page<LoanModel> combinedPage = new PageImpl<>(combinedLoans.subList(start, end), pageable, combinedLoans.size());

        Page<LoanModel> loansClassificationPage = applyLoanRecordFiltersOnClassification(activityStates, productIds, branch, approvedBy, createdBy,startDate,endDate, acctOrLoanAcctNo, pageable);
        // Combine the two lists into one
        List<LoanModel> combinedLoans = new ArrayList<>(loansPage.getContent());
        combinedLoans.addAll(loansClassificationPage.getContent());

        // Remove duplicates if necessary
        Set<LoanModel> uniqueLoans = new LinkedHashSet<>(combinedLoans);
        combinedLoans = new ArrayList<>(uniqueLoans);

// Create a new Page of LoanModel with combined results
        int start = Math.min((int) pageable.getOffset(), combinedLoans.size());
        int end = Math.min((start + pageable.getPageSize()), combinedLoans.size());
        Page<LoanModel> combinedPage = new PageImpl<>(combinedLoans.subList(start, end), pageable, combinedLoans.size());

        // Convert entities to DTOs
        Page<LoanResponseBodyDto> loanDtoPage = combinedPage.map(model -> {
            loanResponse = commonUtil.getLoanResponseBodyDto(model);
            return loanResponse;
        });
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                "","",startTime,"dashboard-loan-record-filters", changedFields.toString(), null, "", "","","","","", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    private Page<LoanModel> applyLoanRecordFiltersOnClassification(List<PerfomanceConfigurationEnum> loanStatuses,
                                                                   List<String> productIds, RecordsBranchEnum branch, ApprovalByEnum approvedBy, InitiatedByEnum createdBy,
                                                                   String startDate, String endDate,
                                                                   String acctOrLoanAcctNo, Pageable pageable) {

        return applyLoanRecordFiltersOnPerformanceClassification(loanStatuses,
                productIds, branch, approvedBy, createdBy,
                startDate, endDate,
                PRODUCT_TYPE_NAME, acctOrLoanAcctNo, pageable, loanRepository);
    }


    private Page<LoanModel> applyRecordFilters(List<PerfomanceConfigurationEnum> loanStatuses,
                                               List<String> productIds, RecordsBranchEnum branch, ApprovalByEnum approvedBy, InitiatedByEnum createdBy,
                                               String startDate, String endDate,
                                               String acctOrLoanAcctNo, Pageable pageable) {

        return applyLoanRecordFilters(loanStatuses,
                productIds, branch, approvedBy, createdBy,
                startDate, endDate,
                PRODUCT_TYPE_NAME, acctOrLoanAcctNo, pageable, loanRepository);
    }

    //FILTERING LOAN REQUESTS
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoanRequestsWithFilters(List<LoanFilterRequestStatus> loanStatuses, String reviewers, RequestsBranchEnum branch
            , ApprovalByEnum sentTo, InitiatedByEnum initiatedBy, String startDate, String endDate
            , String acctNo, Pageable pageable) {

        startTime = LocalDateTime.now();
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanActivityState> activityStates = retrieveLoanActivityStates(loanStatuses);
        // Apply filters based on the provided parameters
        Page<LoanRequestModel> loansPage = applyFilters(activityStates, reviewers, branch, sentTo, initiatedBy,startDate,endDate, PRODUCT_TYPE_NAME, acctNo, pageable, loanRequestRepository);

        // Convert entities to DTOs
        Page<LoanResponseBodyDto> loanDtoPage = loansPage.map(loanRequest -> {
            loanResponse = commonUtil.getLoanResponseBodyDto(loanRequest, false);
            return loanResponse;
        });
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                "","",startTime,"dashboard-loan-request-filter", changedFields.toString(), null, "", "","","","","", httpServletRequest);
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

    public ResponseBodyWrapperDto<RecordDashboardSummaryDto> getRecordDashboardSummary(ApprovalByEnum sentTo, InitiatedByEnum initiatedBy, RecordsBranchEnum branch) {
        return DashboardFiltersCommonUtil.getRecordDashboardSummary(sentTo, initiatedBy, branch, true, PRODUCT_TYPE_NAME, systemsAuditUtil, auditLogPublisherService, applicationStageCountCriteria);
    }
}
