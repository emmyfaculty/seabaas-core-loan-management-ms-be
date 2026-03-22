package co.peerless.seabaas.services;

import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LoanRequestReview;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.repository.lms.BulkLoanSummaryRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRequestUploadRepository;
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
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class BulkLoanLiquidationAsyncProcessor {

    private final LoggerUtil log;
    private final BulkLoanSummaryRepository bulkLoanSummaryRepository;
    private final LoanLiquidationRequestUploadRepository loanLiquidationRequestUploadRepository;
    private final LoanLiquidationService loanLiquidationService;
    private final SystemUserAuthenticationService systemUserAuthenticationService;

    public BulkLoanLiquidationAsyncProcessor(LoggerUtil log,
                                             BulkLoanSummaryRepository bulkLoanSummaryRepository,
                                             LoanLiquidationRequestUploadRepository loanLiquidationRequestUploadRepository,
                                             LoanLiquidationService loanLiquidationService,
                                             SystemUserAuthenticationService systemUserAuthenticationService) {
        this.log = log;
        this.bulkLoanSummaryRepository = bulkLoanSummaryRepository;
        this.loanLiquidationRequestUploadRepository = loanLiquidationRequestUploadRepository;
        this.loanLiquidationService = loanLiquidationService;
        this.systemUserAuthenticationService = systemUserAuthenticationService;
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
            requests.forEach(request -> {
                request.setStatus(LoanStatus.FAILED);
                request.setStatusDescription("Async bulk liquidation approval failed: " + errorMessage);
                request.setDateUpdated(now);
            });
            loanLiquidationRequestUploadRepository.saveAll(requests);
            summary.setFailedCount(requests.size());
            summary.setSuccessfulCount(0);
            bulkLoanSummaryRepository.save(summary);
        }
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
