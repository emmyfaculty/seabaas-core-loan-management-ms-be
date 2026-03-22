package co.peerless.seabaas.services;

import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.BulkUploadProperties;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.request.BulkLiquidationSearchCriteria;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LiquidationStatus;
import co.peerless.seabaas.enums.LoanBookingType;
import co.peerless.seabaas.enums.LoanRequestReview;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.repository.lms.BulkLoanSummaryRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRequestUploadRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.specification.BulkLiquidationRequestSpecification;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.FileUtil;
import co.peerless.seabaas.util.LoggerUtil;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BulkLoanLiquidationService {

    private final LoggerUtil log;
    private final BulkUploadProperties bulkUploadProperties;
    private final BulkLoanSummaryRepository bulkLoanSummaryRepository;
    private final DocumentUploadClient documentUploadClient;
    private final LoanLiquidationRequestUploadRepository loanLiquidationRequestUploadRepository;
    private final LoanRepository loanRepository;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final LoanLiquidationRepository loanLiquidationRepository;
    private final LoanLiquidationService loanLiquidationService;

    public BulkLoanLiquidationService(LoggerUtil log,
                                      BulkUploadProperties bulkUploadProperties,
                                      BulkLoanSummaryRepository bulkLoanSummaryRepository,
                                      DocumentUploadClient documentUploadClient,
                                      LoanLiquidationRequestUploadRepository loanLiquidationRequestUploadRepository,
                                      LoanRepository loanRepository,
                                      LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator,
                                      LoanLiquidationRepository loanLiquidationRepository,
                                      LoanLiquidationService loanLiquidationService) {
        this.log = log;
        this.bulkUploadProperties = bulkUploadProperties;
        this.bulkLoanSummaryRepository = bulkLoanSummaryRepository;
        this.documentUploadClient = documentUploadClient;
        this.loanLiquidationRequestUploadRepository = loanLiquidationRequestUploadRepository;
        this.loanRepository = loanRepository;
        this.loanOutstandingBalanceCalculator = loanOutstandingBalanceCalculator;
        this.loanLiquidationRepository = loanLiquidationRepository;
        this.loanLiquidationService = loanLiquidationService;
    }

    public List<LoanLiquidationRequestUploadModel> processBulkLiquidationUploadFile(MultipartFile file, LoanTypesEnum loanType) {
        validateRequest(file, loanType);

        final String batchId = UUID.randomUUID().toString();
        final String originalFilename = file.getOriginalFilename();
        final String renamedFilename = buildBulkLoanLiquidationUploadFilename(batchId, originalFilename);
        final MultipartFile dmsFile = new co.peerless.seabaas.util.RenamedMultipartFile(file, renamedFilename);

        DocumentUploadResponse uploadResponse = uploadFileToDocumentService(dmsFile);
        String fileId = null;
        String fileUrl = null;
        String uploadFileName = null;
        if (uploadResponse != null && uploadResponse.getData() != null) {
            fileId = uploadResponse.getData().getId();
            fileUrl = uploadResponse.getData().getUrl();
            uploadFileName = uploadResponse.getData().getFileName();
        }

        File tempFile = FileUtil.createTempFile(file, "bulk_loan_liquidation_upload_", ".csv");
        List<LoanLiquidationRequestUploadModel> requests = parseBulkLiquidationCsv(tempFile, batchId, loanType);
        if (requests.isEmpty()) {
            throw new BadRequestException("No bulk liquidation records found to process.");
        }
        return batchSaveRequests(requests, batchId, loanType, originalFilename, fileId, fileUrl, uploadFileName);
    }

    public BulkLoanApprovalResponse processBulkLiquidationApproval(String batchId, String status, String comment) {
        log.info("Processing bulk loan liquidation approval for batchId: {}, status: {}", batchId, status);

        BulkLoanSummaryModel summary = bulkLoanSummaryRepository
                .findByBatchIdAndStatus(batchId, BulkUploadStatus.VALIDATED.name())
                .orElseThrow(() -> new BadRequestException(
                        "Batch not found or not in VALIDATED status. Batch ID: " + batchId));

        List<LoanLiquidationRequestUploadModel> pendingRequests =
                loanLiquidationRequestUploadRepository.findByBatchIdAndStatus(batchId, LoanStatus.VALIDATED);

        if (pendingRequests.isEmpty()) {
            return BulkLoanApprovalResponse.builder()
                    .batchId(batchId)
                    .totalCount(0)
                    .approvedCount(0)
                    .failedCount(0)
                    .message("No validated bulk liquidation requests found for this batch")
                    .build();
        }

        UserProfileDto currentUserProfile = CommonUtil.getCurrentUserProfile();
        String reviewerName = String.format("%s %s", currentUserProfile.getFirstname(), currentUserProfile.getLastname());
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        summary.setReviewedBy(reviewerName);
        summary.setReviewedById(currentUserProfile.getId());
        summary.setReviewedDate(now);

        int approvedCount = 0;
        int failedCount = 0;

        if ("APPROVE".equalsIgnoreCase(status)) {

            Map<LiquidationEvent, List<LoanLiquidationRequestUploadModel>> grouped =
                    pendingRequests.stream()
                            .collect(Collectors.groupingBy(LoanLiquidationRequestUploadModel::getLiquidationType));

            ProcessingResult fullResult = processLiquidationApprovals(
                    grouped.getOrDefault(LiquidationEvent.FULL_LIQUIDATION, Collections.emptyList()), comment, true);
            ProcessingResult partialResult = processLiquidationApprovals(
                    grouped.getOrDefault(LiquidationEvent.PARTIAL_LIQUIDATION, Collections.emptyList()), comment, false);

            // Mark unsupported liquidation types as failed
            List<LoanLiquidationRequestUploadModel> unsupported = grouped.entrySet().stream()
                    .filter(e -> e.getKey() != LiquidationEvent.FULL_LIQUIDATION
                            && e.getKey() != LiquidationEvent.PARTIAL_LIQUIDATION)
                    .flatMap(e -> e.getValue().stream())
                    .collect(Collectors.toList());
            if (!unsupported.isEmpty()) {
                Timestamp now2 = Timestamp.valueOf(LocalDateTime.now());
                unsupported.forEach(r -> {
                    r.setStatus(LoanStatus.FAILED);
                    r.setStatusDescription("Unsupported liquidation type for bulk approval: " + r.getLiquidationType());
                    r.setDateUpdated(now2);
                });
                loanLiquidationRequestUploadRepository.saveAll(unsupported);
            }

            approvedCount = fullResult.approvedCount + partialResult.approvedCount;
            failedCount = fullResult.failedCount + partialResult.failedCount + unsupported.size();

            if (failedCount == 0) {
                summary.setStatus(BulkUploadStatus.APPROVED.name());
            } else if (approvedCount == 0) {
                summary.setStatus(BulkUploadStatus.FAILED.name());
            } else {
                summary.setStatus(BulkUploadStatus.APPROVED.name());
            }
        } else if ("REJECT".equalsIgnoreCase(status)) {
            for (LoanLiquidationRequestUploadModel request : pendingRequests) {
                request.setStatus(LoanStatus.CLOSED_REJECTED);
                request.setStatusDescription(comment != null && !comment.trim().isEmpty()
                        ? comment
                        : "Bulk loan liquidation request rejected");
                request.setDateUpdated(now);
                failedCount++;
            }
            loanLiquidationRequestUploadRepository.saveAll(pendingRequests);
            summary.setStatus(BulkUploadStatus.REJECTED.name());
        } else {
            throw new BadRequestException("Invalid status. Must be APPROVE or REJECT");
        }

        summary.setSuccessfulCount(approvedCount);
        summary.setFailedCount(failedCount);
        summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
        bulkLoanSummaryRepository.save(summary);

        String message = String.format("Processed %d bulk liquidation requests: %d approved, %d failed",
                pendingRequests.size(), approvedCount, failedCount);

        return BulkLoanApprovalResponse.builder()
                .batchId(batchId)
                .totalCount(pendingRequests.size())
                .approvedCount(approvedCount)
                .failedCount(failedCount)
                .message(message)
                .reviewedBy(summary.getReviewedBy())
                .reviewedById(summary.getReviewedById())
                .reviewedDate(summary.getReviewedDate())
                .build();
    }

    public List<LoanLiquidationRequestUploadModel> fetchBulkLiquidationRequestsByBatchId(
            String batchId,
            BulkLiquidationSearchCriteria criteria) {
        BulkLoanSummaryModel summary = bulkLoanSummaryRepository.findByBatchId(batchId)
                .orElseThrow(() -> new BadRequestException("Batch not found with ID: " + batchId));

        if (!LoanBookingType.LIQUIDATION.equals(summary.getLoanBookingType())) {
            throw new BadRequestException("Batch is not a bulk liquidation batch");
        }

        BulkLiquidationSearchCriteria effectiveCriteria = criteria == null
                ? BulkLiquidationSearchCriteria.builder().build()
                : criteria;
        effectiveCriteria.setBatchId(batchId);
        if (effectiveCriteria.getIsDeleted() == null) {
            effectiveCriteria.setIsDeleted(false);
        }

        return loanLiquidationRequestUploadRepository.findAll(
                BulkLiquidationRequestSpecification.withSearchCriteria(effectiveCriteria));
    }

    private List<LoanLiquidationRequestUploadModel> parseBulkLiquidationCsv(File tempFile, String batchId, LoanTypesEnum loanType) {
        List<LoanLiquidationRequestUploadModel> requests = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(tempFile))) {
            String line;
            Map<String, Integer> headerMap = null;
            int rowIndex = 0;
            List<String[]> dataRows = new ArrayList<>();

            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }

                String[] values = parseCsvLine(line);

                if (rowIndex == 0) {
                    headerMap = createHeaderMap(values);
                    validateBulkLiquidationHeaders(headerMap);
                } else {
                    if (isEmptyLiquidationRow(values, headerMap)) {
                        continue;
                    }
                    dataRows.add(values);
                }
                rowIndex++;
            }

            if (rowIndex < 2) {
                throw new BadRequestException("CSV file must contain at least a header row and one data row");
            }

            final Map<String, Integer> finalHeaderMap = headerMap;
            Map<String, Long> loanAccountCounts = dataRows.stream()
                    .map(values -> normalizeText(getValueByHeader(values, finalHeaderMap, "Loan Account")))
                    .filter(account -> account != null && !account.isEmpty())
                    .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

            Set<String> duplicateLoanAccounts = loanAccountCounts.entrySet().stream()
                    .filter(entry -> entry.getValue() > 1)
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toSet());

            List<String> uniqueLoanAccounts = new ArrayList<>(loanAccountCounts.keySet());
            Map<String, LoanModel> loansByAccount = uniqueLoanAccounts.isEmpty()
                    ? Collections.emptyMap()
                    : loanRepository.findByLoanAccountIn(uniqueLoanAccounts).stream()
                    .collect(Collectors.toMap(LoanModel::getLoanAccount, Function.identity(), (first, second) -> first));

            int dataRowNumber = 2;
            for (String[] values : dataRows) {
                LoanLiquidationRequestUploadModel request = parseLiquidationRow(
                        values,
                        finalHeaderMap,
                        dataRowNumber,
                        batchId,
                        loanType,
                        loansByAccount,
                        duplicateLoanAccounts
                );
                requests.add(request);
                dataRowNumber++;
            }
        } catch (IOException e) {
            log.error("Error processing bulk liquidation CSV file: {}", e.getMessage(), e);
            throw new BadRequestException("Error processing CSV file: " + e.getMessage());
        } finally {
            FileUtil.deleteTempFile(tempFile);
        }

        return requests;
    }

    private LoanLiquidationRequestUploadModel parseLiquidationRow(String[] values,
                                                                  Map<String, Integer> headerMap,
                                                                  int rowNumber,
                                                                  String batchId,
                                                                  LoanTypesEnum loanType,
                                                                  Map<String, LoanModel> loansByAccount,
                                                                  Set<String> duplicateLoanAccounts) {
        LoanLiquidationRequestUploadModel request = new LoanLiquidationRequestUploadModel();
        request.setBatchId(batchId);
        request.setRowNumber(rowNumber);
        request.setLoanType(loanType.name());
        request.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        request.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));

        List<String> errors = new ArrayList<>();

        String loanAccount = getValueByHeader(values, headerMap, "Loan Account");
        request.setLoanAccount(normalizeText(loanAccount));
        if (request.getLoanAccount() == null) {
            errors.add("Loan account is required");
        }

        String justification = getValueByHeader(values, headerMap, "Liquidation Justification");
        request.setLiquidationJustification(normalizeText(justification));
        if (request.getLiquidationJustification() == null) {
            errors.add("Liquidation justification is required");
        }

        String amountValue = getValueByHeader(values, headerMap, "Liquidation Amount");
        BigDecimal liquidationAmount = parsePositiveAmount(amountValue, errors);
        request.setLiquidationAmount(liquidationAmount);

        String notificationValue = getValueByHeader(values, headerMap, "Loan Account Closure Notification");
        Boolean notifyCustomer = parseYesNo(notificationValue, errors);
        request.setNotifyCustomer(notifyCustomer);

        String liquidationTypeValue = getValueByHeader(values, headerMap, "Loan Liquidation Type");
        LiquidationEvent liquidationType = parseLiquidationType(liquidationTypeValue, errors);
        request.setLiquidationType(liquidationType);

        LoanModel loan = null;
        if (request.getLoanAccount() != null) {
            if (duplicateLoanAccounts.contains(request.getLoanAccount())) {
                errors.add("Duplicate record found for loan account in upload file");
            } else {
                loan = loansByAccount.get(request.getLoanAccount());
            }

            if (loan == null && !duplicateLoanAccounts.contains(request.getLoanAccount())) {
                errors.add("Loan account not found");
            } else {
                if (loan != null) {
                    request.setLoanId(loan.getLoanId());
                    request.setCustomerId(loan.getCustomerId());
                    request.setCustomerName(loan.getCustomerName());
                    request.setCustomerNumber(loan.getCustomerNumber());
                    request.setProductName(loan.getProductName());
                    request.setLoanType(loan.getLoanTypeName() != null ? loan.getLoanTypeName() : loanType.name());

                    if (loan.getLoanTypeName() != null && !loan.getLoanTypeName().equalsIgnoreCase(loanType.name())) {
                        errors.add(String.format(
                                "Loan type %s does not match the selected bulk liquidation type %s",
                                loan.getLoanTypeName(),
                                loanType.name()
                        ));
                    }

                    if (!Arrays.asList(LoanStatus.DISBURSED, LoanStatus.EXPIRED).contains(loan.getStatus())) {
                        errors.add("Loan is neither disbursed nor expired and cannot be liquidated");
                    }
                }
            }
        }

        if (loan != null) {
            LoanOutstandingBalanceDto outstandingBalance = loanOutstandingBalanceCalculator.calculate(loan, true);
            request.setTotalOutstandingPrincipalAmount(zeroIfNull(outstandingBalance.getTotalPrincipalOwed()));
            request.setTotalOutstandingInterestAmount(zeroIfNull(outstandingBalance.getTotalInterestAccrued()));
            request.setTotalOutstandingAmount(zeroIfNull(outstandingBalance.getTotalOutstandingAmountOwed()));

            if (request.getTotalOutstandingAmount().compareTo(BigDecimal.ZERO) <= 0) {
                errors.add("Customer has no outstanding loan amount");
            }

            if (liquidationType != null) {
                Optional<co.peerless.seabaas.model.lms.LoanLiquidationModel> pendingLiquidation = loanLiquidationRepository
                        .findByLoanIdAndStatusAndLiquidationEvent(loan.getLoanId(), LiquidationStatus.PENDING_APPROVAL, liquidationType);
                if (pendingLiquidation.isPresent()) {
                    errors.add(String.format("A %s loan request for this loan is still pending approval",
                            liquidationType.name().replace("_", " ").toLowerCase()));
                }
            }

            if (liquidationAmount != null && liquidationType != null && request.getTotalOutstandingAmount() != null) {
                validateLiquidationAmount(liquidationType, liquidationAmount, request.getTotalOutstandingAmount(), errors);
            }
        }

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        request.setCreatedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        request.setCreatedById(userProfile.getId());

        if (errors.isEmpty()) {
            request.setStatus(LoanStatus.VALIDATED);
            request.setStatusDescription("Validation successful");
        } else {
            request.setStatus(LoanStatus.FAILED);
            request.setStatusDescription(String.join("; ", errors));
        }

        return request;
    }

    private List<LoanLiquidationRequestUploadModel> batchSaveRequests(List<LoanLiquidationRequestUploadModel> requests,
                                                                      String batchId,
                                                                      LoanTypesEnum loanType,
                                                                      String fileName,
                                                                      String fileId,
                                                                      String fileUrl,
                                                                      String uploadFileName) {
        int batchSize = bulkUploadProperties.getBatchSize();
        List<LoanLiquidationRequestUploadModel> savedRequests = new ArrayList<>();

        for (int i = 0; i < requests.size(); i += batchSize) {
            int endIndex = Math.min(i + batchSize, requests.size());
            List<LoanLiquidationRequestUploadModel> batch = requests.subList(i, endIndex);
            savedRequests.addAll(loanLiquidationRequestUploadRepository.saveAll(batch));
        }

        saveBulkUploadSummary(savedRequests, batchId, loanType, fileName, fileId, fileUrl, uploadFileName);
        return savedRequests;
    }

    private void saveBulkUploadSummary(List<LoanLiquidationRequestUploadModel> requests,
                                       String batchId,
                                       LoanTypesEnum loanType,
                                       String fileName,
                                       String fileId,
                                       String fileUrl,
                                       String uploadFileName) {
        int totalCount = requests.size();
        int successfulCount = (int) requests.stream()
                .filter(request -> LoanStatus.VALIDATED.equals(request.getStatus()))
                .count();
        int failedCount = totalCount - successfulCount;
        BigDecimal totalAmount = requests.stream()
                .map(LoanLiquidationRequestUploadModel::getLiquidationAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId(batchId);
        summary.setLoanBookingType(LoanBookingType.LIQUIDATION);
        summary.setTotalCount(totalCount);
        summary.setSuccessfulCount(successfulCount);
        summary.setFailedCount(failedCount);
        summary.setTotalAmount(totalAmount);
        summary.setStatus(successfulCount == 0 ? BulkUploadStatus.FAILED.name() : BulkUploadStatus.VALIDATED.name());
        summary.setLoanType(loanType.name());
        summary.setFileName(fileName);
        summary.setFileId(fileId);
        summary.setFileUrl(fileUrl);
        summary.setUploadFileName(uploadFileName);
        summary.setCreatedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        summary.setCreatedById(userProfile.getId());
        summary.setDateCreated(now);
        summary.setDateUpdated(now);

        bulkLoanSummaryRepository.save(summary);
    }

    private ProcessingResult processLiquidationApprovals(List<LoanLiquidationRequestUploadModel> requests, String comment,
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

    private static class ProcessingResult {
        private final int approvedCount;
        private final int failedCount;

        private ProcessingResult(int approvedCount, int failedCount) {
            this.approvedCount = approvedCount;
            this.failedCount = failedCount;
        }
    }

    public void deleteBulkLiquidationBatch(String batchId) {
        BulkLoanSummaryModel summary = bulkLoanSummaryRepository.findByBatchId(batchId)
                .orElseThrow(() -> new BadRequestException("Batch not found with ID: " + batchId));

        if (!LoanBookingType.LIQUIDATION.equals(summary.getLoanBookingType())) {
            throw new BadRequestException("Batch is not a bulk liquidation batch");
        }

        if (BulkUploadStatus.APPROVED.name().equals(summary.getStatus()) ||
                BulkUploadStatus.REJECTED.name().equals(summary.getStatus())) {
            throw new BadRequestException("Cannot delete a batch in " + summary.getStatus() + " status");
        }

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        if (!Objects.equals(summary.getCreatedById(), userProfile.getId())) {
            throw new BadRequestException("Deletion denied! You cannot delete a batch you did not initiate.");
        }

        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String deletedByName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

        summary.setIsDeleted(true);
        summary.setDeletedDate(now);
        summary.setDeletedBy(deletedByName);
        summary.setDeletedById(userProfile.getId());
        summary.setLastModifiedBy(deletedByName);
        summary.setLastModifiedById(userProfile.getId());
        summary.setLastModifiedDate(now);
        bulkLoanSummaryRepository.save(summary);

        List<LoanLiquidationRequestUploadModel> requests =
                loanLiquidationRequestUploadRepository.findByBatchId(batchId);
        if (!requests.isEmpty()) {
            requests.forEach(r -> {
                r.setIsDeleted(true);
                r.setDateUpdated(now);
            });
            loanLiquidationRequestUploadRepository.saveAll(requests);
        }

        log.info("Soft deleted bulk liquidation batch {} and {} associated request(s)", batchId, requests.size());
    }

    public void deleteBulkLiquidationRequest(UUID requestId) {
        LoanLiquidationRequestUploadModel request = loanLiquidationRequestUploadRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Request not found with ID: " + requestId));

        if (Boolean.TRUE.equals(request.getIsDeleted())) {
            throw new BadRequestException("Request has already been deleted");
        }

        BulkLoanSummaryModel summary = bulkLoanSummaryRepository.findByBatchId(request.getBatchId())
                .orElseThrow(() -> new BadRequestException("Batch not found for request: " + requestId));

        if (BulkUploadStatus.APPROVED.name().equals(summary.getStatus()) ||
                BulkUploadStatus.REJECTED.name().equals(summary.getStatus())) {
            throw new BadRequestException("Cannot delete a request from a batch in " + summary.getStatus() + " status");
        }

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        if (!Objects.equals(summary.getCreatedById(), userProfile.getId())) {
            throw new BadRequestException("Deletion denied! You cannot delete a request you did not initiate.");
        }

        request.setIsDeleted(true);
        request.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
        loanLiquidationRequestUploadRepository.save(request);

        log.info("Soft deleted bulk liquidation request {} from batch {}", requestId, request.getBatchId());
    }

    private DocumentUploadResponse uploadFileToDocumentService(MultipartFile file) {
        try {
            DocumentUploadResponse response = documentUploadClient.uploadDocument(
                    file,
                    "AWS_S3",
                    "Others",
                    "LOAN_MANAGEMENT",
                    ""
            );
            if (response != null && response.isSuccess()) {
                return response;
            }

            String errorMessage = response != null ? response.getMessage() : "Unknown error";
            throw new BadRequestException("Failed to upload file to document service: " + errorMessage);
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("Failed to upload file to document service: " + e.getMessage());
        }
    }

    private void validateRequest(MultipartFile file, LoanTypesEnum loanType) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is empty, please populate your CSV file");
        }
        if (loanType == null) {
            throw new BadRequestException("Loan type is required");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".csv")) {
            throw new BadRequestException("Invalid file format. Please upload a .csv file");
        }
    }

    private String buildBulkLoanLiquidationUploadFilename(String batchId, String originalFilename) {
        String ext = ".csv";
        if (originalFilename != null) {
            int dot = originalFilename.lastIndexOf('.');
            if (dot >= 0 && dot < originalFilename.length() - 1) {
                ext = originalFilename.substring(dot).toLowerCase();
            }
        }
        String ts = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        return "BULK_LOAN_LIQUIDATION_" + batchId + "_" + ts + ext;
    }

    private String[] parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder currentValue = new StringBuilder();

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    currentValue.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                values.add(currentValue.toString().trim());
                currentValue = new StringBuilder();
            } else {
                currentValue.append(c);
            }
        }

        values.add(currentValue.toString().trim());
        return values.toArray(new String[0]);
    }

    private Map<String, Integer> createHeaderMap(String[] headers) {
        Map<String, Integer> headerMap = new HashMap<>();
        for (int i = 0; i < headers.length; i++) {
            if (headers[i] != null && !headers[i].trim().isEmpty()) {
                String normalizedHeader = headers[i]
                        .replace("\uFEFF", "")
                        .trim()
                        .toLowerCase()
                        .replaceAll("\\s+", " ");
                headerMap.put(normalizedHeader, i);
            }
        }
        return headerMap;
    }

    private void validateBulkLiquidationHeaders(Map<String, Integer> headerMap) {
        String[] requiredHeaders = {
                "Loan Account",
                "Loan Liquidation Type",
                "Liquidation Amount",
                "Liquidation Justification",
                "Loan Account Closure Notification"
        };

        List<String> missingHeaders = new ArrayList<>();
        for (String header : requiredHeaders) {
            if (!headerMap.containsKey(header.toLowerCase())) {
                missingHeaders.add(header);
            }
        }

        if (!missingHeaders.isEmpty()) {
            throw new BadRequestException("Missing required headers: " + String.join(", ", missingHeaders));
        }
    }

    private boolean isEmptyLiquidationRow(String[] values, Map<String, Integer> headerMap) {
        String loanAccount = getValueByHeader(values, headerMap, "Loan Account");
        return loanAccount == null || loanAccount.trim().isEmpty();
    }

    private String getValueByHeader(String[] values, Map<String, Integer> headerMap, String headerName) {
        Integer index = headerMap.get(headerName.toLowerCase());
        if (index == null || index >= values.length) {
            return null;
        }
        return values[index] == null ? null : values[index].trim();
    }

    private String normalizeText(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private BigDecimal parsePositiveAmount(String value, List<String> errors) {
        if (value == null || value.trim().isEmpty()) {
            errors.add("Liquidation amount is required");
            return null;
        }

        try {
            BigDecimal amount = new BigDecimal(value.trim());
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                errors.add("Liquidation amount must be a positive number");
            }
            return amount;
        } catch (NumberFormatException ex) {
            errors.add("Liquidation amount must be numeric");
            return null;
        }
    }

    private Boolean parseYesNo(String value, List<String> errors) {
        if (value == null || value.trim().isEmpty()) {
            errors.add("Loan account closure notification is required");
            return null;
        }

        if ("YES".equalsIgnoreCase(value.trim())) {
            return true;
        }
        if ("NO".equalsIgnoreCase(value.trim())) {
            return false;
        }

        errors.add("Loan account closure notification accepts only Yes or No");
        return null;
    }

    private LiquidationEvent parseLiquidationType(String value, List<String> errors) {
        if (value == null || value.trim().isEmpty()) {
            errors.add("Liquidation type is required");
            return null;
        }

        String normalizedValue = value.trim().toUpperCase();
        if ("FULL".equals(normalizedValue)) {
            return LiquidationEvent.FULL_LIQUIDATION;
        }
        if ("PART".equals(normalizedValue) || "PARTIAL".equals(normalizedValue)) {
            return LiquidationEvent.PARTIAL_LIQUIDATION;
        }

        errors.add("Liquidation type field accepts only Full or Part");
        return null;
    }

    private void validateLiquidationAmount(LiquidationEvent liquidationType,
                                           BigDecimal liquidationAmount,
                                           BigDecimal totalOutstandingAmount,
                                           List<String> errors) {
        if (liquidationType == LiquidationEvent.FULL_LIQUIDATION
                && liquidationAmount.compareTo(totalOutstandingAmount) != 0) {
            errors.add("liquidation amount not equal to total outstanding amount");
        }

        if (liquidationType == LiquidationEvent.PARTIAL_LIQUIDATION) {
            if (liquidationAmount.compareTo(totalOutstandingAmount) >= 0) {
                errors.add("liquidation amount not less than total outstanding amount");
            }
        }
    }

    private BigDecimal zeroIfNull(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }
}
