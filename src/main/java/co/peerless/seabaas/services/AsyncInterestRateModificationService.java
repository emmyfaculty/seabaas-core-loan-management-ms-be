package co.peerless.seabaas.services;


import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.model.lms.InterestRateHistoryModel;
import co.peerless.seabaas.model.lms.LoanInterestUploadModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.repository.lms.*;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;

@Service
@Slf4j
@RequiredArgsConstructor
public class AsyncInterestRateModificationService {
    private final LoanRepository loanRepository;
    private final CommonUtil commonUtil;
    private final SystemsAuditUtil systemsAuditUtil;
    private final LoanActivityRepository loanActivityRepository;
    private final AuditLogPublisherService auditLogPublisherService;
    private final LoanInterestUploadRepository loanInterestUploadRepository;
    private final BulkLoanSummaryRepository bulkLoanSummaryRepository;
    private final InterestRateHistoryRepository interestRateHistoryRepository;
    private final LoanRepaymentScheduleServiceV1 loanRepaymentScheduleServiceV1;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;

    @Transactional
    @Async
    public void processBatchRejection(BulkLoanSummaryModel bulkLoanSummaryModel,
                                      List<LoanInterestUploadModel> loanInterestUploadModels,
                                      UserProfileDto userProfileDto,
                                      AuditMetaInfoDto auditMetaInfoDto,
                                      HttpServletRequest httpServletRequest) {

        String loanActivityState = "REJECTED INTEREST RATE CHANGE REQUEST";
        String loanActivityComment = "Rejected interest rate change by ";
        String loanActivityNextAction = "REJECTED";
        for (LoanInterestUploadModel loanInterestUploadModel : loanInterestUploadModels) {
            log.info("Starting rejection  of interest rate update for loan account: {} - " +
                    "inside rejectBatch method | Approving interest rate change", loanInterestUploadModel.getLoanAccount());

            updateAndStoreLoanInterestUpdateRequest(loanInterestUploadModel, LoanStatus.CLOSED_REJECTED,
                    LoanStatus.FAILED,
                    LoanActivityState.IN_ISSUE, userProfileDto);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Reject interest rate change", "", auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loanInterestUploadModel.getLoanAccount(),
                    "", "", "", "",
                    httpServletRequest);

            commonUtil.logLoanActivities(loanInterestUploadModel.getRequestId(), loanActivityState,
                    loanActivityComment + userProfileDto.getFirstname(), userProfileDto, loanActivityNextAction,
                    loanActivityRepository);
        }
        updateBatchStatus(bulkLoanSummaryModel, userProfileDto, BulkUploadStatus.REJECTED.name());
    }

    @Transactional
    @Async
    public void processBatchApproval(BulkLoanSummaryModel bulkLoanSummaryModel,
                                     List<LoanInterestUploadModel> loanInterestUploadModels,
                                     UserProfileDto userProfileDto,
                                     AuditMetaInfoDto auditMetaInfoDto,
                                     HttpServletRequest httpServletRequest) {

        String loanActivityState = "APPROVED INTEREST RATE CHANGE";
        String loanActivityComment = "Approved interest rate change by ";
        String loanActivityNextAction = "APPROVED";

        List<String> batchApprovalStatusTracker = new ArrayList<>();
        for (LoanInterestUploadModel loanInterestUploadModel : loanInterestUploadModels) {
            log.info("Starting Approval  of interest rate update review for loan account: {} - " +
                    "inside approveBatch method | Approving interest rate change", loanInterestUploadModel.getLoanAccount());
            LoanModel loan = null;
            try {
                loan = loanRepository.findByLoanAccountNumber(loanInterestUploadModel.getLoanAccount());
                if (loan != null) {
                    log.info("inside approveBatch method | Loan found for account: {}, Current Interest Rate: {}%",
                            loan.getLoanAccount(), loanInterestUploadModel.getInterestRate());

                    //Accrue up to T-1 (old rate)
                    //Freeze/Persist accrued interest

                    //update rate
                    BigDecimal previousInterestRate = loan.getInterestRate();
                    updateLoanInterestRate(loan, loanInterestUploadModel.getNewInterestRate(), userProfileDto);

                    //log rate history
                    logRateHistory(loan, loanInterestUploadModel.getNewInterestRate(), previousInterestRate, userProfileDto);

                    //re-calculate repayment schedule for schedules that are not_due
                    loanRepaymentScheduleService.recalculateInterestForExistingSchedule(loan, previousInterestRate);

                    //Update future accrual logic
                } else {
                    loanInterestUploadModel.setMessage("No disbursed loan with account number " + loanInterestUploadModel.getLoanAccount());
                    updateAndStoreLoanInterestUpdateRequest(loanInterestUploadModel, LoanStatus.FAILED,
                            LoanStatus.FAILED,
                            LoanActivityState.IN_REVIEW, userProfileDto);
                    batchApprovalStatusTracker.add(BulkUploadStatus.FAILED.name());
                    continue;
                }
                updateAndStoreLoanInterestUpdateRequest(loanInterestUploadModel, LoanStatus.APPROVED,
                        LoanStatus.SUCCESSFUL,
                        LoanActivityState.APPROVED, userProfileDto);
                batchApprovalStatusTracker.add(BulkUploadStatus.APPROVED.name());
            } catch (Exception e) {
                log.error("Exception approving interest rate change: {}", e.getMessage(), e);
                loanInterestUploadModel.setMessage("Unable to approve request. Please try again.");
                updateAndStoreLoanInterestUpdateRequest(loanInterestUploadModel, LoanStatus.FAILED,
                        LoanStatus.FAILED,
                        LoanActivityState.IN_REVIEW, userProfileDto);
                batchApprovalStatusTracker.add(BulkUploadStatus.FAILED.name());
                continue;
            }

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Review interest rate change", "", auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loan.getLoanAccount(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(), loanActivityState,
                    loanActivityComment + userProfileDto.getFirstname(), userProfileDto, loanActivityNextAction,
                    loanActivityRepository);

        }

        if (batchApprovalStatusTracker.contains(BulkUploadStatus.APPROVED.name())) {
            if (batchApprovalStatusTracker.contains(BulkUploadStatus.FAILED.name())){
                updateBatchStatus(bulkLoanSummaryModel, userProfileDto, BulkUploadStatus.PARTIALLY_COMPLETED.name());
            }
            updateBatchStatus(bulkLoanSummaryModel, userProfileDto, BulkUploadStatus.APPROVED.name());
        }else {
            updateBatchStatus(bulkLoanSummaryModel, userProfileDto, BulkUploadStatus.FAILED.name());
        }
    }

    private void logRateHistory(LoanModel loan, BigDecimal newInterestRate,
                                BigDecimal previousInterestRate,
                                UserProfileDto userProfile){
        String reviewerFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        InterestRateHistoryModel interestRateHistoryModel = new InterestRateHistoryModel();
        interestRateHistoryModel.setNewRate(newInterestRate);
        interestRateHistoryModel.setOldRate(previousInterestRate);
        interestRateHistoryModel.setLoanId(loan.getLoanId());
        interestRateHistoryModel.setInitiatedBy(reviewerFullName);
        interestRateHistoryModel.setCreatedTime(LocalDateTime.now());
//        interestRateHistoryRepository.saveAndFlush(interestRateHistoryModel);
    }

    private void updateBatchStatus(BulkLoanSummaryModel summary,
                                   UserProfileDto userProfile,
                                   String batchStatus) {
        String reviewerFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        summary.setStatus(batchStatus);
        summary.setLastModifiedBy(reviewerFullName);
        summary.setLastModifiedById(userProfile.getId());
        summary.setLastModifiedDate(getCurrentTimestamp());
        bulkLoanSummaryRepository.save(summary);
    }

    private void updateAndStoreLoanInterestUpdateRequest(LoanInterestUploadModel loanInterestUploadModel,
                                                         LoanStatus requestStatus,
                                                         LoanStatus status,
                                                         LoanActivityState loanActivityState,
                                                         UserProfileDto userProfileDto) {

        String reviewerFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        loanInterestUploadModel.setRequestStatus(requestStatus);
        loanInterestUploadModel.setStatus(status);
        loanInterestUploadModel.setApplicationStage(loanActivityState);
        loanInterestUploadModel.setReviewer(reviewerFullName);
        loanInterestUploadModel.setReviewedById(userProfileDto.getId());
//        loanInterestUploadModel.setRequestStatus(RequestStatusEnum.ACTIVE);
        loanInterestUploadModel.setLastModifiedById(userProfileDto.getId());
        loanInterestUploadModel.setLastModifiedDate(getCurrentTimestamp());
        loanInterestUploadModel.setLastModifiedBy(reviewerFullName);
        loanInterestUploadModel.setProcessed(true);
        loanInterestUploadRepository.save(loanInterestUploadModel);
    }

    private void updateLoanInterestRate(LoanModel loan, BigDecimal newInterestRate, UserProfileDto userProfileDto) {
        String reviewerFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        loan.setInterestRate(newInterestRate);
        loan.setLastModifiedBy(reviewerFullName);
        loan.setLastModifiedById(userProfileDto.getId());
        loan.setLastModifiedDate(getCurrentTimestamp());
        loanRepository.save(loan);
        log.info("Updated interest rate for loan account: {} to {}%", loan.getLoanAccount(), newInterestRate);
    }
}
