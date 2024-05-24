package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.ApplicationStageCountDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.RecordDashboardSummaryDto;
import com.bazaratech.seabaas.dto.response.RequestDashboardSummaryDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.ApprovalByEnum;
import com.bazaratech.seabaas.enums.InitiatedByEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.interfaces.LoanModelInterface;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.criteriaquery.ApplicationStageCountCriteria;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;

public class DashboardFiltersCommonUtil {

    public static ResponseBodyWrapperDto<RecordDashboardSummaryDto> getRecordDashboardSummary(
            HttpServletRequest httpServletRequest,
            UserProfileDto userProfile,
            String token,
            ApprovalByEnum sentTo,
            InitiatedByEnum initiatedBy,
            String branch,
            boolean includeProductType,
            String productTypeName,
            SystemsAuditUtil systemsAuditUtil,
            AuditLogPublisherService auditLogPublisherService,
            ApplicationStageCountCriteria applicationStageCountCriteria) {
        LocalDateTime startTime = LocalDateTime.now();
        RecordDashboardSummaryDto recordDashboardSummaryDto = new RecordDashboardSummaryDto();
        long totalCount = 0;

        List<ApplicationStageCountDto> applicationStageCountDtos = retrieveApplicationStageCountDtos(sentTo, initiatedBy, userProfile.getId(), branch, null, true, productTypeName, applicationStageCountCriteria);

        for (ApplicationStageCountDto applicationStageCountDto : applicationStageCountDtos) {
            if (applicationStageCountDto.getApplicationStage() != null) {
                switch (applicationStageCountDto.getApplicationStage()) {
                    case APPROVED:
                        recordDashboardSummaryDto.setApproved(applicationStageCountDto.getCount());
                        totalCount += applicationStageCountDto.getCount();
                        break;
                    case PERFORMING:
                        recordDashboardSummaryDto.setPerforming(applicationStageCountDto.getCount());
                        totalCount += applicationStageCountDto.getCount();
                        break;
                    case NON_PERFORMING:
                        recordDashboardSummaryDto.setNonPerforming(applicationStageCountDto.getCount());
                        totalCount += applicationStageCountDto.getCount();
                        break;
                    case CLOSED:
                        recordDashboardSummaryDto.setClosed(applicationStageCountDto.getCount());
                        totalCount += applicationStageCountDto.getCount();
                        break;
                }
            }
        }
        recordDashboardSummaryDto.setAll(totalCount);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, "", "",
                startTime, "dashboard-filter-record-summary", "");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), recordDashboardSummaryDto);
    }

    private static List<ApplicationStageCountDto> retrieveApplicationStageCountDtos(ApprovalByEnum sentToOrApprovedBy,
                                                                                    InitiatedByEnum initiatedByOrCreatedBy,
                                                                                    UUID userId,
                                                                                    String branch,
                                                                                    Boolean isLoanRequest,
                                                                                    Boolean isLoanRecord,
                                                                                    String PRODUCT_TYPE_NAME, ApplicationStageCountCriteria applicationStageCountCriteria) {
        if (initiatedByOrCreatedBy != null) {
            switch (initiatedByOrCreatedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByApplicationStage(userId, null, null,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, null, branch,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

                case SYSTEM_WIDE:
                    break;
            }
        }

        // Apply filtering logic based on sentTo
        if (sentToOrApprovedBy != null) {
            switch (sentToOrApprovedBy) {
                case ME:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, userId, null,
                            isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);
                case MY_TEAM:
                    return applicationStageCountCriteria.countAllByApplicationStage(null, null, branch,
                            isLoanRequest, isLoanRecord,PRODUCT_TYPE_NAME);

                case SYSTEM_WIDE:
                    break;
            }
        }

        return applicationStageCountCriteria.countAllByApplicationStage(null, null, null,
                isLoanRequest, isLoanRecord, PRODUCT_TYPE_NAME);

    }


    public static ResponseBodyWrapperDto<RequestDashboardSummaryDto> getRequestDashboardSummary(
            HttpServletRequest httpServletRequest,
            UserProfileDto userProfile,
            String token,
            ApprovalByEnum sentTo,
            InitiatedByEnum initiatedBy,
            String branch,
            boolean includeProductType,
            String productTypeName,
            SystemsAuditUtil systemsAuditUtil,
            AuditLogPublisherService auditLogPublisherService,
            ApplicationStageCountCriteria applicationStageCountCriteria
    ) {
        LocalDateTime startTime = LocalDateTime.now();
        RequestDashboardSummaryDto requestDashboardSummaryDto = new RequestDashboardSummaryDto();
        long totalCount = 0;

        List<ApplicationStageCountDto> applicationStageCountDtos = retrieveApplicationStageCountDtos(sentTo, initiatedBy, userProfile.getId(), branch, true, null, productTypeName, applicationStageCountCriteria);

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
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, "", "",
                startTime, "dashboard-filter-request-summary", "");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), requestDashboardSummaryDto);
    }


    public static <T extends LoanModelInterface> ResponseBodyWrapperDto<LoanResponseBodyDto> cancelLoan(
            UUID loanId,
            HttpServletRequest httpServletRequest,
            UserProfileDto userProfile,
            String token,
            JpaRepository<T, UUID> loanRepository,
            SystemsAuditUtil systemsAuditUtil,
            AuditLogPublisherService auditLogPublisherService,LoanActivityRepository loanActivityRepository
    ) {
        LocalDateTime startTime = LocalDateTime.now();

        Optional<T> existingLoanOptional = loanRepository.findById(loanId);
        //.orElseThrow(() -> new NotFoundException("Loan with loan id: " + loanId + " not found"));
        assert existingLoanOptional.isPresent();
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
        try {
            loanRepository.save(existingLoan);
        }catch (Exception e){
            e.printStackTrace();
        }


        // log loan activities
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest,
                "", "", startTime, "cancel-loan", "");
        logLoanActivities(existingLoan, LoanActivityState.CANCELLED, "Individual loan booking cancelled by " +
                String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()), loanActivityRepository);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    private static void logLoanActivities(LoanModelInterface loan, LoanActivityState state, String message, LoanActivityRepository loanActivityRepository) {
        LoanActivityModel loanActivityModel = new LoanActivityModel();
        loanActivityModel.setCreatedBy(loan.getCreatedBy());
        loanActivityModel.setLoanId(loan.getLoanId());
        loanActivityModel.setDateCreated(getCurrentTimestamp());
        loanActivityModel.setAction(state); //The state depends on the loan approval level
        loanActivityModel.setCreatedById(loan.getCreatedById());
        loanActivityModel.setCommentText(message);
        loanActivityModel.setTenantId(loan.getTenantId());
        loanActivityModel.setLoanId(loan.getLoanId());

        loanActivityRepository.save(loanActivityModel);
    }

    private static ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");
        return statusDto;
    }
}
