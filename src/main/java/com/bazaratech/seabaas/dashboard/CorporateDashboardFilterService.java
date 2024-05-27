package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.ApplicationStageCountDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.RecordDashboardSummaryDto;
import com.bazaratech.seabaas.dto.response.RequestDashboardSummaryDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.ApprovalByEnum;
import com.bazaratech.seabaas.enums.InitiatedByEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanFilterRecordStatus;
import com.bazaratech.seabaas.enums.LoanFilterRequestStatus;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRequestModel;
import com.bazaratech.seabaas.model.criteriaquery.ApplicationStageCountCriteria;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.repository.LoanRequestRepository;
import com.bazaratech.seabaas.util.DashboardFiltersCommonUtil;
import com.bazaratech.seabaas.util.ModelMapperUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.common.base.Strings;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.CommonUtil.getLoanResponseBodyDto;
import static com.bazaratech.seabaas.util.DashboardFiltersCommonUtil.applyFilters;
import static com.bazaratech.seabaas.util.DashboardFiltersCommonUtil.applyLoanRecordFilters;

@Service
@Slf4j
public class CorporateDashboardFilterService {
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
    private final String PRODUCT_TYPE_NAME = LoanTypesEnum.CORPORATE.toString();
    List<String> LOAN_TYPES = List.of(LoanTypesEnum.CORPORATE.toString());
    Map<String, String> changedFields = new HashMap<>();

    public CorporateDashboardFilterService(LoanRepository loanRepository,
                                           LoanRequestRepository loanRequestRepository, LoanActivityRepository loanActivityRepository, SystemsAuditUtil systemsAuditUtil,
                                           AuditLogPublisherService auditLogPublisherService, ApplicationStageCountCriteria applicationStageCountCriteria) {
        this.loanRepository = loanRepository;
        this.loanRequestRepository = loanRequestRepository;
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
            , HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {

        startTime = LocalDateTime.now();
        Timestamp fromDate = getFormattedDate(extractDatePartFromString(startDate).atStartOfDay(), START_OF_DAY_DATE_FORMAT);
        LocalDateTime endDateLocalDateTime = LocalDateTime.of(extractDatePartFromString(endDate), LocalTime.MAX); // This formats the date to 2024-04-08 23:59:0000 (sets it to midnight)
        Timestamp toDate = getFormattedDate(endDateLocalDateTime, END_OF_DAY_DATE_FORMAT);

        Page<LoanResponseBodyDto> loans = loanRepository.findAllByLastModifiedDateBetweenAndRequestStatusAndLoanTypeNameInOrderByDateCreatedDesc(fromDate, toDate, RequestStatusEnum.ACTIVE, pageable,LOAN_TYPES)
                .map(model -> {
                    loanResponse = getLoanResponseBodyDto(model);
                    return loanResponse;
                });
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "",""
                ,startTime,"dashboard-filter", changedFields.toString());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    private ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }

    public ResponseBodyWrapperDto<RequestDashboardSummaryDto> getRequestDashboardSummary(HttpServletRequest httpServletRequest
            , UserProfileDto userProfile, String token, ApprovalByEnum sentTo, InitiatedByEnum initiatedBy, String branch) {
        return DashboardFiltersCommonUtil.getRequestDashboardSummary(httpServletRequest, userProfile, token, sentTo, initiatedBy, branch, true, PRODUCT_TYPE_NAME, systemsAuditUtil, auditLogPublisherService, applicationStageCountCriteria);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> cancelLoan(UUID loanId, HttpServletRequest httpServletRequest
            , UserProfileDto userProfile, String token) {
        return DashboardFiltersCommonUtil.cancelLoan(loanId,
                httpServletRequest,
                userProfile,
                token,
                loanRequestRepository,
                systemsAuditUtil,
                auditLogPublisherService, loanActivityRepository);
    }

    //FILTERING LOAN RECORDS
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansRecordsWithFilters(List<LoanFilterRecordStatus> loanStatus, List<String> productIds, String branch,
                                                                                           ApprovalByEnum approvedBy, InitiatedByEnum createdBy,
                                                                                           String startDate, String endDate,
                                                                                           Pageable pageable, HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {
        startTime = LocalDateTime.now();

        List<LoanActivityState> activityStates = retrieveLoanActivityStates(loanStatus);
        // Apply filters based on the provided parameters
        Page<LoanModel> loansPage = applyRecordFilters(userProfile, activityStates, productIds, branch, approvedBy, createdBy,startDate,endDate, pageable);

        // Convert entities to DTOs
        Page<LoanResponseBodyDto> loanDtoPage = loansPage.map(model -> {
            loanResponse = getLoanResponseBodyDto(model);
            return loanResponse;
        });
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest,
                "","",startTime,"dashboard-loan-record-filters", changedFields.toString());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }


    private Page<LoanModel> applyRecordFilters(UserProfileDto userProfile, List<LoanActivityState> loanStatuses,
                                               List<String> productIds, String branch, ApprovalByEnum approvedBy, InitiatedByEnum createdBy,
                                               String startDate, String endDate,
                                               Pageable pageable) {

        return applyLoanRecordFilters(userProfile, loanStatuses,
                productIds, branch, approvedBy, createdBy,
                 startDate, endDate,
                 pageable, loanRepository, PRODUCT_TYPE_NAME);
    }

    //FILTERING LOAN REQUESTS
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoanRequestsWithFilters(List<LoanFilterRequestStatus> loanStatuses, String reviewers, String branch
            , ApprovalByEnum sentTo, InitiatedByEnum initiatedBy, String startDate, String endDate
            , Pageable pageable, HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {

        startTime = LocalDateTime.now();

        List<LoanActivityState> activityStates = retrieveLoanActivityStates(loanStatuses);
        // Apply filters based on the provided parameters
        Page<LoanRequestModel> loansPage = applyFilters(userProfile, activityStates, reviewers, branch, sentTo, initiatedBy,startDate,endDate, pageable, loanRequestRepository, PRODUCT_TYPE_NAME);

        // Convert entities to DTOs
        Page<LoanResponseBodyDto> loanDtoPage = loansPage.map(loanRequest -> {
            loanResponse = getLoanResponseBodyDto(loanRequest);

            return loanResponse;
        });
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest,
                "","",startTime,"dashboard-loan-request-filter", changedFields.toString());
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

    public ResponseBodyWrapperDto<RecordDashboardSummaryDto> getRecordDashboardSummary(HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token, ApprovalByEnum sentTo, InitiatedByEnum initiatedBy, String branch) {
        return DashboardFiltersCommonUtil.getRecordDashboardSummary(httpServletRequest, userProfile, token, sentTo, initiatedBy, branch, true, PRODUCT_TYPE_NAME, systemsAuditUtil, auditLogPublisherService, applicationStageCountCriteria);
    }
}
