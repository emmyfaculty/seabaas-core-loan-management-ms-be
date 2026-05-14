package co.peerless.seabaas.services;

import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LiquidationStatus;
import co.peerless.seabaas.enums.LoanRequestReview;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.repository.lms.BulkLoanSummaryRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRequestUploadRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.util.LoggerUtil;
import co.peerless.seabaas.util.TokenContextHolder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BulkLoanLiquidationAsyncProcessor {

    private final LoggerUtil log;
    private final BulkLoanSummaryRepository bulkLoanSummaryRepository;
    private final LoanLiquidationRequestUploadRepository loanLiquidationRequestUploadRepository;
    private final LoanLiquidationService loanLiquidationService;
    private final SystemUserAuthenticationService systemUserAuthenticationService;
    private final LoanRepository loanRepository;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final LoanLiquidationRepository loanLiquidationRepository;

    public BulkLoanLiquidationAsyncProcessor(LoggerUtil log,
                                             BulkLoanSummaryRepository bulkLoanSummaryRepository,
                                             LoanLiquidationRequestUploadRepository loanLiquidationRequestUploadRepository,
                                             LoanLiquidationService loanLiquidationService,
                                             SystemUserAuthenticationService systemUserAuthenticationService,
                                             LoanRepository loanRepository,
                                             LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator,
                                             LoanLiquidationRepository loanLiquidationRepository) {
        this.log = log;
        this.bulkLoanSummaryRepository = bulkLoanSummaryRepository;
        this.loanLiquidationRequestUploadRepository = loanLiquidationRequestUploadRepository;
        this.loanLiquidationService = loanLiquidationService;
        this.systemUserAuthenticationService = systemUserAuthenticationService;
        this.loanRepository = loanRepository;
        this.loanOutstandingBalanceCalculator = loanOutstandingBalanceCalculator;
        this.loanLiquidationRepository = loanLiquidationRepository;
    }

    @Async("asyncTaskExecutor")
    public void processBulkLiquidationUploadAsync(String batchId, UserProfileDto uploaderProfile) {
        BulkLoanSummaryModel summary = null;
        List<LoanLiquidationRequestUploadModel> pendingRequests = new ArrayList<>();
        try {
            String accessToken = systemUserAuthenticationService.getSystemUserToken();
            TokenContextHolder.setSystemToken(accessToken);
            setApprovalSecurityContext(uploaderProfile, accessToken);

            summary = bulkLoanSummaryRepository.findByBatchId(batchId)
                    .orElseThrow(() -> new IllegalStateException("Batch not found with ID: " + batchId));

            pendingRequests =
                    loanLiquidationRequestUploadRepository.findByBatchIdAndStatus(batchId, LoanStatus.PENDING);

            Map<String, LoanModel> loansByAccount = loanRepository.findByLoanAccountIn(
                            pendingRequests.stream()
                                    .map(LoanLiquidationRequestUploadModel::getLoanAccount)
                                    .filter(account -> account != null && !account.isBlank())
                                    .distinct()
                                    .toList())
                    .stream()
                    .collect(Collectors.toMap(LoanModel::getLoanAccount, Function.identity(), (first, second) -> first, HashMap::new));

            Timestamp now = Timestamp.valueOf(LocalDateTime.now());
            for (LoanLiquidationRequestUploadModel request : pendingRequests) {
                List<String> errors = new ArrayList<>();
                try {
                    LoanModel loan = loansByAccount.get(request.getLoanAccount());

                    if (loan == null) {
                        errors.add("Loan account not found");
                    } else {
                        populateLoanDetails(request, loan);

                        if (loan.getLoanTypeName() != null && !loan.getLoanTypeName().equalsIgnoreCase(request.getLoanType())) {
                            errors.add(String.format(
                                    "Loan type %s does not match the selected bulk liquidation type %s",
                                    loan.getLoanTypeName(),
                                    request.getLoanType()
                            ));
                        }

                        if (!Arrays.asList(LoanStatus.DISBURSED, LoanStatus.EXPIRED).contains(loan.getStatus())) {
                            errors.add("Loan is neither disbursed nor expired and cannot be liquidated");
                        }

                        LoanOutstandingBalanceDto outstandingBalance = loanOutstandingBalanceCalculator.calculate(loan, true);
                        request.setTotalOutstandingPrincipalAmount(zeroIfNull(outstandingBalance.getTotalPrincipalOwed()));
                        request.setTotalOutstandingInterestAmount(zeroIfNull(outstandingBalance.getTotalInterestAccrued()));
                        request.setTotalOutstandingAmount(zeroIfNull(outstandingBalance.getTotalOutstandingAmountOwed()));

                        if (request.getTotalOutstandingAmount().compareTo(BigDecimal.ZERO) <= 0) {
                            errors.add("Customer has no outstanding loan amount");
                        }

                        if (request.getLiquidationType() != null) {
                            Optional<LoanLiquidationModel> pendingLiquidation = loanLiquidationRepository
                                    .findByLoanIdAndStatusAndLiquidationEvent(loan.getLoanId(), LiquidationStatus.PENDING_APPROVAL, request.getLiquidationType());
                            if (pendingLiquidation.isPresent()) {
                                errors.add(String.format("A %s loan request for this loan is still pending approval",
                                        request.getLiquidationType().name().replace("_", " ").toLowerCase()));
                            }
                        }

                        if (request.getLiquidationAmount() != null
                                && request.getLiquidationType() != null
                                && request.getTotalOutstandingAmount() != null) {
                            validateLiquidationAmount(request.getLiquidationType(), request.getLiquidationAmount(),
                                    request.getTotalOutstandingAmount(), errors);
                            if (errors.isEmpty()) {
                                loanLiquidationService.validateBulkLiquidationFunding(
                                        loan,
                                        outstandingBalance,
                                        request.getLiquidationAmount()
                                );
                            }
                        }
                    }

                    request.setStatus(errors.isEmpty() ? LoanStatus.SUCCESSFUL : LoanStatus.FAILED);
                    request.setStatusDescription(errors.isEmpty()
                            ? "Validation successful"
                            : String.join("; ", errors));
                } catch (Exception ex) {
                    log.error("Unexpected error validating liquidation request for loan account {}: {}",
                            request.getLoanAccount(), ex.getMessage(), ex);
                    request.setStatus(LoanStatus.FAILED);
                    request.setStatusDescription("Unexpected error during validation: " + ex.getMessage());
                }
                request.setDateUpdated(now);
            }

            loanLiquidationRequestUploadRepository.saveAll(pendingRequests);
            log.info("Completed async bulk liquidation upload processing for batchId: {}", batchId);
        } catch (Exception ex) {
            log.error("Async bulk liquidation upload processing failed for batchId {}: {}", batchId, ex.getMessage(), ex);
            Timestamp now = Timestamp.valueOf(LocalDateTime.now());
            List<LoanLiquidationRequestUploadModel> unprocessed = pendingRequests.stream()
                    .filter(r -> r.getStatus() == null || LoanStatus.PENDING.equals(r.getStatus()))
                    .peek(r -> {
                        r.setStatus(LoanStatus.FAILED);
                        r.setStatusDescription("Async processing aborted: " + ex.getMessage());
                        r.setDateUpdated(now);
                    })
                    .toList();
            if (!unprocessed.isEmpty()) {
                loanLiquidationRequestUploadRepository.saveAll(unprocessed);
            }
        } finally {
            if (summary != null) {
                updateUploadSummary(batchId, summary);
            }
            TokenContextHolder.clear();
            SecurityContextHolder.clearContext();
        }
    }

    @Async("asyncTaskExecutor")
    public void processBulkLiquidationApprovalAsync(String batchId, String comment, UserProfileDto approverProfile) {
        try {
            String accessToken = systemUserAuthenticationService.getSystemUserToken();
            TokenContextHolder.setSystemToken(accessToken);
            setApprovalSecurityContext(approverProfile, accessToken);

            BulkLoanSummaryModel summary = bulkLoanSummaryRepository.findByBatchId(batchId)
                    .orElseThrow(() -> new IllegalStateException("Batch not found with ID: " + batchId));

            List<LoanLiquidationRequestUploadModel> requestsToApprove =
                    loanLiquidationRequestUploadRepository.findByBatchIdAndStatus(batchId, LoanStatus.PENDING_APPROVAL);

            if (requestsToApprove.isEmpty()) {
                summary.setStatus(BulkUploadStatus.FAILED.name());
                summary.setFailedCount(summary.getTotalCount());
                summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
                bulkLoanSummaryRepository.save(summary);
                log.info("No pending bulk liquidation approvals found for batchId: {}", batchId);
                return;
            }

            Map<LiquidationEvent, List<LoanLiquidationRequestUploadModel>> grouped =
                    requestsToApprove.stream()
                            .collect(Collectors.groupingBy(LoanLiquidationRequestUploadModel::getLiquidationType));

            ProcessingResult fullResult = processLiquidationApprovals(
                    grouped.getOrDefault(LiquidationEvent.FULL_LIQUIDATION, Collections.emptyList()), comment, true);
            ProcessingResult partialResult = processLiquidationApprovals(
                    grouped.getOrDefault(LiquidationEvent.PARTIAL_LIQUIDATION, Collections.emptyList()), comment, false);

            List<LoanLiquidationRequestUploadModel> unsupported = grouped.entrySet().stream()
                    .filter(entry -> entry.getKey() != LiquidationEvent.FULL_LIQUIDATION
                            && entry.getKey() != LiquidationEvent.PARTIAL_LIQUIDATION)
                    .flatMap(entry -> entry.getValue().stream())
                    .collect(Collectors.toList());
            if (!unsupported.isEmpty()) {
                Timestamp now = Timestamp.valueOf(LocalDateTime.now());
                unsupported.forEach(request -> {
                    request.setStatus(LoanStatus.FAILED);
                    request.setStatusDescription("Unsupported liquidation type for bulk approval: " + request.getLiquidationType());
                    request.setDateUpdated(now);
                });
                loanLiquidationRequestUploadRepository.saveAll(unsupported);
            }

            int approvedCount = fullResult.approvedCount + partialResult.approvedCount;
            int failedCount = fullResult.failedCount + partialResult.failedCount + unsupported.size();

            summary.setSuccessfulCount(approvedCount);
            summary.setFailedCount(failedCount);
            summary.setStatus(resolveFinalStatus(approvedCount, failedCount));
            summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
            bulkLoanSummaryRepository.save(summary);

            log.info("Completed async bulk liquidation approval for batchId: {}, approvedCount: {}, failedCount: {}",
                    batchId, approvedCount, failedCount);
        } catch (Exception ex) {
            log.error("Async bulk liquidation approval failed for batchId {}: {}", batchId, ex.getMessage(), ex);
            markBatchAsFailed(batchId, ex.getMessage());
        } finally {
            TokenContextHolder.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private ProcessingResult processLiquidationApprovals(List<LoanLiquidationRequestUploadModel> requests,
                                                         String comment,
                                                         boolean fullLiquidation) {
        int approvedCount = 0;
        int failedCount = 0;
        List<LoanLiquidationRequestUploadModel> updatedRequests = new ArrayList<>();

        for (LoanLiquidationRequestUploadModel request : requests) {
            try {
                LoanLiquidationModel liquidationModel = loanLiquidationService.createLiquidationRequestForBulkApproval(request);

                RequestReviewDto requestReviewDto = new RequestReviewDto();
                requestReviewDto.setRequestId(liquidationModel.getLoanRequestId());
                requestReviewDto.setApprovalStatus(LoanRequestReview.APPROVED);
                requestReviewDto.setApproverComment(comment);

                ResponseBodyWrapperDto<String> response = fullLiquidation
                        ? loanLiquidationService.reviewFullLoanLiquidation(requestReviewDto)
                        : loanLiquidationService.reviewPartialLoanLiquidation(requestReviewDto);

                request.setStatus(LoanStatus.APPROVED);
                request.setStatusDescription(response.getData());
                approvedCount++;
            } catch (Exception ex) {
                request.setStatus(LoanStatus.FAILED);
                request.setStatusDescription(ex.getMessage());
                failedCount++;
                log.error("Failed to process {} bulk liquidation request for loan account {}: {}",
                        fullLiquidation ? "full" : "partial", request.getLoanAccount(), ex.getMessage(), ex);
            }
            request.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
            updatedRequests.add(request);
        }

        if (!updatedRequests.isEmpty()) {
            loanLiquidationRequestUploadRepository.saveAll(updatedRequests);
        }

        return new ProcessingResult(approvedCount, failedCount);
    }

    private void markBatchAsFailed(String batchId, String errorMessage) {
        Optional<BulkLoanSummaryModel> summaryOptional = bulkLoanSummaryRepository.findByBatchId(batchId);
        if (summaryOptional.isEmpty()) {
            return;
        }

        BulkLoanSummaryModel summary = summaryOptional.get();
        summary.setStatus(BulkUploadStatus.FAILED.name());
        summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
        bulkLoanSummaryRepository.save(summary);

        List<LoanLiquidationRequestUploadModel> requests =
                loanLiquidationRequestUploadRepository.findByBatchIdAndStatus(batchId, LoanStatus.PENDING_APPROVAL);
        if (!requests.isEmpty()) {
            Timestamp now = Timestamp.valueOf(LocalDateTime.now());
            List<LoanLiquidationModel> liquidationsToFail = new ArrayList<>();
            requests.forEach(request -> {
                request.setStatus(LoanStatus.FAILED);
                request.setStatusDescription("Async bulk liquidation approval failed: " + errorMessage);
                request.setDateUpdated(now);
                failPendingLoanLiquidation(request).ifPresent(liquidationsToFail::add);
            });
            loanLiquidationRequestUploadRepository.saveAll(requests);
            if (!liquidationsToFail.isEmpty()) {
                loanLiquidationRepository.saveAll(liquidationsToFail);
            }
            summary.setFailedCount(requests.size());
            summary.setSuccessfulCount(0);
            bulkLoanSummaryRepository.save(summary);
        }
    }

    private Optional<LoanLiquidationModel> failPendingLoanLiquidation(LoanLiquidationRequestUploadModel request) {
        if (request.getLoanId() == null || request.getLiquidationType() == null) {
            return Optional.empty();
        }

        return loanLiquidationRepository
                .findByLoanIdAndStatusAndLiquidationEvent(
                        request.getLoanId(),
                        LiquidationStatus.PENDING_APPROVAL,
                        request.getLiquidationType())
                .map(liquidation -> {
                    liquidation.setStatus(LiquidationStatus.FAILED);
                    liquidation.setDateReviewed(LocalDateTime.now());
                    return liquidation;
                });
    }

    private void markUploadBatchAsFailed(String batchId, String errorMessage) {
        Optional<BulkLoanSummaryModel> summaryOptional = bulkLoanSummaryRepository.findByBatchId(batchId);
        if (summaryOptional.isEmpty()) {
            return;
        }

        BulkLoanSummaryModel summary = summaryOptional.get();
        List<LoanLiquidationRequestUploadModel> requests =
                loanLiquidationRequestUploadRepository.findByBatchIdAndStatus(batchId, LoanStatus.PENDING);
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());

        if (!requests.isEmpty()) {
            requests.forEach(request -> {
                request.setStatus(LoanStatus.FAILED);
                request.setStatusDescription("Async bulk liquidation upload failed: " + errorMessage);
                request.setDateUpdated(now);
            });
            loanLiquidationRequestUploadRepository.saveAll(requests);
        }

        summary.setStatus(BulkUploadStatus.FAILED.name());
        summary.setSuccessfulCount(0);
        summary.setFailedCount(summary.getTotalCount());
        summary.setDateUpdated(now);
        bulkLoanSummaryRepository.save(summary);
    }

    private String resolveFinalStatus(int approvedCount, int failedCount) {
        if (failedCount == 0) {
            return BulkUploadStatus.APPROVED.name();
        }
        if (approvedCount == 0) {
            return BulkUploadStatus.FAILED.name();
        }
        return BulkUploadStatus.APPROVED.name();
    }

    private void updateUploadSummary(String batchId, BulkLoanSummaryModel summary) {
        int successfulCount = (int) loanLiquidationRequestUploadRepository.countByBatchIdAndStatus(batchId, LoanStatus.SUCCESSFUL);
        int failedCount = (int) loanLiquidationRequestUploadRepository.countByBatchIdAndStatus(batchId, LoanStatus.FAILED);

        summary.setSuccessfulCount(successfulCount);
        summary.setFailedCount(failedCount);
        summary.setStatus(successfulCount == 0 ? BulkUploadStatus.FAILED.name() : BulkUploadStatus.VALIDATED.name());
        summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
        bulkLoanSummaryRepository.save(summary);
    }

    private void populateLoanDetails(LoanLiquidationRequestUploadModel request, LoanModel loan) {
        request.setLoanId(loan.getLoanId());
        request.setCustomerId(loan.getCustomerId());
        request.setCustomerName(loan.getCustomerName());
        request.setCustomerNumber(loan.getCustomerNumber());
        request.setProductName(loan.getProductName());
        request.setCurrency(loan.getCurrency());
    }

    private void validateLiquidationAmount(LiquidationEvent liquidationType,
                                           BigDecimal liquidationAmount,
                                           BigDecimal totalOutstandingAmount,
                                           List<String> errors) {
        if (liquidationType == LiquidationEvent.FULL_LIQUIDATION
                && liquidationAmount.compareTo(totalOutstandingAmount) != 0) {
            errors.add("liquidation amount not equal to total outstanding amount");
        }

        if (liquidationType == LiquidationEvent.PARTIAL_LIQUIDATION
                && liquidationAmount.compareTo(totalOutstandingAmount) >= 0) {
            errors.add("liquidation amount not less than total outstanding amount");
        }
    }

    private BigDecimal zeroIfNull(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    private void setApprovalSecurityContext(UserProfileDto approverProfile, String systemToken) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        List<SimpleGrantedAuthority> authorities = approverProfile.getPermissions() != null
                ? approverProfile.getPermissions().stream().map(SimpleGrantedAuthority::new).collect(Collectors.toList())
                : new ArrayList<>();

        if (Boolean.TRUE.equals(approverProfile.getIs_superuser())
                && authorities.stream().noneMatch(auth -> "SUPER_ADMIN".equals(auth.getAuthority()))) {
            authorities.add(new SimpleGrantedAuthority("SUPER_ADMIN"));
        }

        UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
                approverProfile,
                systemToken,
                authorities
        );
        context.setAuthentication(authenticationToken);
        SecurityContextHolder.setContext(context);
    }

    private static class ProcessingResult {
        private final int approvedCount;
        private final int failedCount;

        private ProcessingResult(int approvedCount, int failedCount) {
            this.approvedCount = approvedCount;
            this.failedCount = failedCount;
        }
    }
}
