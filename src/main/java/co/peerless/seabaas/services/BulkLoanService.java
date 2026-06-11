package co.peerless.seabaas.services;

import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.BulkUploadProperties;
import co.peerless.seabaas.dto.request.BulkLoanSearchCriteria;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.BulkLoanBatchResponse;
import co.peerless.seabaas.dto.response.BulkLoanPageResponse;
import co.peerless.seabaas.dto.response.BulkUploadStatsResponse;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.LoanBookingType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.util.TokenContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Predicate;
import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestAccrualOptionEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.enums.LoanUploadType;
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.repository.lms.BulkLoanRequestRepository;
import co.peerless.seabaas.repository.lms.BulkLoanSummaryRepository;
import co.peerless.seabaas.repository.lms.LoanUploadRepository;
import co.peerless.seabaas.repository.lms.specification.BulkLoanRequestSpecification;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.FileUtil;
import co.peerless.seabaas.util.LoanUploadUtil;
import co.peerless.seabaas.util.LoggerUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;

@Service
public class BulkLoanService {

    @Autowired
    private LoggerUtil log;

    private final LoanUploadRepository repository;
    private final BulkUploadProperties bulkUploadProperties;
    private final BulkLoanSummaryRepository bulkLoanSummaryRepository;
    private final DocumentUploadClient documentUploadClient;
    private final BulkLoanProcessorAsync bulkLoanProcessorAsync;
    private final SystemUserAuthenticationService systemUserAuthenticationService;
    private final BulkLoanRequestRepository bulkLoanRequestRepository;
    private final CamsService camsService;


    public BulkLoanService(LoanUploadRepository repository,
                           BulkUploadProperties bulkUploadProperties,
                           BulkLoanSummaryRepository bulkLoanSummaryRepository,
                           DocumentUploadClient documentUploadClient,
                           BulkLoanProcessorAsync bulkLoanProcessorAsync,
                           SystemUserAuthenticationService systemUserAuthenticationService,
                           BulkLoanRequestRepository bulkLoanRequestRepository,
                           CamsService camsService) {
        this.repository = repository;
        this.bulkUploadProperties = bulkUploadProperties;
        this.bulkLoanSummaryRepository = bulkLoanSummaryRepository;
        this.documentUploadClient = documentUploadClient;
        this.bulkLoanProcessorAsync = bulkLoanProcessorAsync;
        this.systemUserAuthenticationService = systemUserAuthenticationService;
        this.bulkLoanRequestRepository = bulkLoanRequestRepository;
        this.camsService = camsService;
    }

    /**
     * Process bulk upload file and save directly to BulkLoanRequestModel, bypassing LoanUploadModel.
     * @param file The CSV file to process
     * @param loanType The loan type
     * @return List of BulkLoanRequestModel records
     */
    public List<BulkLoanRequestModel> processBulkUploadFileToBulkRequest(MultipartFile file, LoanTypesEnum loanType) {
        validateRequest(file);

        // Create batchId up-front so we can rename the uploaded file deterministically before sending to DMS
        final String batchId = UUID.randomUUID().toString();

        // Keep the user-provided filename for audit/display; use a renamed filename for the DMS upload
        final String originalFilename = file.getOriginalFilename();
        final String renamedFilename = buildBulkLoanBookingUploadFilename(batchId, originalFilename);
        final MultipartFile dmsFile = new co.peerless.seabaas.util.RenamedMultipartFile(file, renamedFilename);

        // Upload the file to document management service before processing
        DocumentUploadResponse uploadResponse = uploadFileToDocumentService(dmsFile);
        String fileId = null;
        String fileUrl = null;
        String uploadFileName = null;
        if (uploadResponse != null && uploadResponse.getData() != null) {
            fileId = uploadResponse.getData().getId();
            fileUrl = uploadResponse.getData().getUrl();
            uploadFileName = uploadResponse.getData().getFileName();
            log.info("File uploaded to document service: fileId={}, fileUrl={}", fileId, fileUrl);
        }

        File tempFile = FileUtil.createTempFile(file, "bulk_loan_upload_", ".csv");
        List<BulkLoanRequestModel> bulkLoanRequests = parseBulkUploadCsvToBulkRequest(tempFile, loanType);
        log.info("Bulk loan request count: {}", bulkLoanRequests.size());
        if (bulkLoanRequests.isEmpty()) {
            log.info("No valid bulk loan requests found to save.");
            throw new BadRequestException("No valid bulk loan requests found to process.");
        }
        return batchSaveBulkLoanRequests(bulkLoanRequests, batchId, loanType, originalFilename, fileId, fileUrl, uploadFileName);
    }

    private String buildBulkLoanBookingUploadFilename(String batchId, String originalFilename) {
        // Preserve extension if present; default to .csv (bulk loan booking upload validation requires CSV)
        String ext = ".csv";
        if (originalFilename != null) {
            int dot = originalFilename.lastIndexOf('.');
            if (dot >= 0 && dot < originalFilename.length() - 1) {
                ext = originalFilename.substring(dot).toLowerCase();
            }
        }
        String ts = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        return "BULK_LOAN_BOOKING_" + batchId + "_" + ts + ext;
    }

    private List<BulkLoanRequestModel> parseBulkUploadCsvToBulkRequest(File tempFile, LoanTypesEnum loanType) {
        List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(tempFile))) {
            String line;
            Map<String, Integer> headerMap = null;
            int rowIndex = 0;

            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }

                String[] values = parseCsvLine(line);

                if (rowIndex == 0) {
                    headerMap = createHeaderMap(values);
                    validateBulkUploadHeaders(headerMap, values);
                } else {
                    int expectedColumnCount = headerMap.size();
                    if (values.length != expectedColumnCount) {
                        log.warn("Row {} has {} columns but expected {}. Skipping row.", rowIndex + 1, values.length, expectedColumnCount);
                        continue;
                    }

                    if (isEmptyBulkUploadRow(values, headerMap)) {
                        log.debug("Skipping empty row at index: {}", rowIndex);
                        continue;
                    }
                    List<String> errors = new ArrayList<>();
                    BulkLoanRequestModel bulkLoan = parseBulkUploadRowToBulkRequest(errors, values, headerMap);
                    bulkLoan.setLoanTypeName(loanType.name());
                    String validationErrors = validateBulkLoanRequest(bulkLoan, errors);
                    if (validationErrors.isEmpty()) {
                        bulkLoan.setStatus(LoanStatus.PENDING);
                        bulkLoan.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
                        bulkLoanRequests.add(bulkLoan);
                        log.debug("Added bulk loan request for row {}: acctNo={}", rowIndex + 1, bulkLoan.getAcctNo());
                    } else {
                        bulkLoan.setStatus(LoanStatus.FAILED);
                        bulkLoan.setFailureReason(validationErrors);
                        bulkLoan.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
                        bulkLoanRequests.add(bulkLoan);
                        log.warn("Added failed bulk loan request at row {}: {}", rowIndex + 1, validationErrors);
                    }
                }
                rowIndex++;
            }

            if (rowIndex < 2) {
                throw new BadRequestException("CSV file must contain at least a header row and one data row");
            }
        } catch (IOException e) {
            log.error("Error processing bulk upload CSV file: {}", e.getMessage(), e);
            throw new BadRequestException("Error processing CSV file: " + e.getMessage());
        } finally {
            FileUtil.deleteTempFile(tempFile);
        }
        return bulkLoanRequests;
    }

    private BulkLoanRequestModel parseBulkUploadRowToBulkRequest(List<String> errors, String[] values, Map<String, Integer> headerMap) {
        BulkLoanRequestModel bulkLoan = new BulkLoanRequestModel();

        // Account number -> acct_no
        String acctNo = getValueByHeader(values, headerMap, "Account number");
        if (acctNo != null && !acctNo.trim().isEmpty() && acctNo.trim().matches("\\d+")) {
            bulkLoan.setAcctNo(acctNo.trim());
        }

        // Customer id will be populated from account details in the processing stage
        // Removed: Customer id -> customer_id from CSV

        // Product Code -> product_code
        String productCode = getValueByHeader(values, headerMap, "Product code");
        if (productCode != null && !productCode.trim().isEmpty()) {
            bulkLoan.setProductCode(productCode.trim());
            log.debug("Set product code: {}", productCode.trim());
        }

        // Loan purpose -> loan_purpose
        String loanPurpose = getValueByHeader(values, headerMap, "Loan purpose");
        bulkLoan.setLoanPurpose(loanPurpose);

        // Principal amount -> principal
        String principalStr = getValueByHeader(values, headerMap, "Principal amount");
        if (principalStr != null && !principalStr.trim().isEmpty() && principalStr.trim().matches("\\d+(\\.\\d+)?")) {
            bulkLoan.setPrincipal(new BigDecimal(principalStr.trim()));
        }

        // Interest rate -> interest_rate
        String interestRateStr = getValueByHeader(values, headerMap, "Interest rate");
        if (interestRateStr != null && !interestRateStr.trim().isEmpty() && interestRateStr.trim().matches("\\d+(\\.\\d+)?")) {
            bulkLoan.setInterestRate(new BigDecimal(interestRateStr.trim()));
        }

        // Loan tenor value -> tenor_value
        String loanTenorValue = getValueByHeader(values, headerMap, "Loan tenor value");
        if (loanTenorValue != null && !loanTenorValue.trim().isEmpty()) {
            try {
                bulkLoan.setTenorValue(Integer.parseInt(loanTenorValue.trim()));
            } catch (NumberFormatException e) {
                log.warn("Unable to parse tenor value from: {}", loanTenorValue);
                errors.add("Incorrect loan tenor value " + loanTenorValue);
            }
        }

        // Loan tenor period -> tenor_period
        String loanTenorPeriod = getValueByHeader(values, headerMap, "Loan tenor period");
        if (loanTenorPeriod != null && !loanTenorPeriod.trim().isEmpty()) {
            String normalizedPeriod = loanTenorPeriod.trim().toUpperCase();
            if (normalizedPeriod.equals("MONTHS")) {
                bulkLoan.setTenorPeriod(LoanTenorPeriod.MONTHS);
            } else if (normalizedPeriod.equals("YEARS")) {
                bulkLoan.setTenorPeriod(LoanTenorPeriod.YEARS);
            } else if (normalizedPeriod.equals("WEEKS")) {
                bulkLoan.setTenorPeriod(LoanTenorPeriod.WEEKS);
            } else if (normalizedPeriod.equals("DAYS")) {
                bulkLoan.setTenorPeriod(LoanTenorPeriod.DAYS);
            } else if (normalizedPeriod.equals("HOURS")) {
                bulkLoan.setTenorPeriod(LoanTenorPeriod.HOURS);
            } else {
                errors.add("Incorrect loan tenor  " + normalizedPeriod);;
            }
        }

        // Repayment pattern -> repayment_pattern
        String repaymentPattern = getValueByHeader(values, headerMap, "Repayment pattern");
        if (repaymentPattern != null && !repaymentPattern.trim().isEmpty()) {
            String normalizedPattern = repaymentPattern.trim().toUpperCase();
            if (normalizedPattern.equalsIgnoreCase("Equal Principal (Reducing Balance)")) {
                bulkLoan.setRepaymentPattern(LoanRepaymentPattern.EQUAL_PRINCIPAL.name());
            } else if (normalizedPattern.equalsIgnoreCase("Equal Installment (Fixed)")) {
                bulkLoan.setRepaymentPattern(LoanRepaymentPattern.FIXED.name());
            } else if (normalizedPattern.equalsIgnoreCase("BULLET")) {
                bulkLoan.setRepaymentPattern(LoanRepaymentPattern.BULLET.name());
                bulkLoan.setBulletType(BulletType.NO_REPAYMENT);
            } else if (normalizedPattern.equalsIgnoreCase("Equal Installment (Reducing Balance)")) {
                bulkLoan.setRepaymentPattern(LoanRepaymentPattern.REDUCING_BALANCE.name());
            } else {
                bulkLoan.setRepaymentPattern(repaymentPattern);
                errors.add("Incorrect repayment pattern " + repaymentPattern);

            }
        }



        // Repayment frequency -> repayment_frequency
        String repaymentFrequency = getValueByHeader(values, headerMap, "Repayment frequency");
        if (repaymentFrequency != null && !repaymentFrequency.trim().isEmpty()) {
            String normalizedFrequency = repaymentFrequency.trim().toUpperCase().replace(" ", "_").replace("-", "_");
            if (normalizedFrequency.contains("DAILY") || normalizedFrequency.contains("DAY")) {
                bulkLoan.setRepaymentFrequency(LoanRepaymentFrequency.DAILY);
            } else if (normalizedFrequency.contains("WEEKLY") || normalizedFrequency.contains("WEEK")) {
                bulkLoan.setRepaymentFrequency(LoanRepaymentFrequency.WEEKLY);
            } else if (normalizedFrequency.contains("MONTHLY") || normalizedFrequency.contains("MONTH")) {
                bulkLoan.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY);
            } else if (normalizedFrequency.contains("QUARTERLY") || normalizedFrequency.contains("QUARTER")) {
                bulkLoan.setRepaymentFrequency(LoanRepaymentFrequency.QUARTERLY);
            } else if (normalizedFrequency.contains("BI_ANNUAL") || normalizedFrequency.contains("BIANNUAL") || normalizedFrequency.contains("SEMI_ANNUAL")) {
                bulkLoan.setRepaymentFrequency(LoanRepaymentFrequency.BI_ANNUALLY);
            } else if (normalizedFrequency.contains("ANNUAL") || normalizedFrequency.contains("YEAR")) {
                bulkLoan.setRepaymentFrequency(LoanRepaymentFrequency.ANNUALLY);
            } else {
                errors.add("Incorrect repayment frequency");
            }
        }

        // Disbursement account -> disburse_acct
        String disburseAcct = getValueByHeader(values, headerMap, "Disbursement account");
        if (disburseAcct != null && !disburseAcct.trim().isEmpty() && disburseAcct.trim().matches("\\d+")) {
            bulkLoan.setDisburseAcct(disburseAcct.trim());
        }

        // Repayment account -> repayment_acct
        String repaymentAcct = getValueByHeader(values, headerMap, "Repayment account");
        if (repaymentAcct != null && !repaymentAcct.trim().isEmpty() && repaymentAcct.trim().matches("\\d+")) {
            bulkLoan.setRepaymentAcct(repaymentAcct.trim());
        }
        String daoCode = getValueByHeader(values, headerMap, "DAO code");
        bulkLoan.setRelationshipOfficerCode(daoCode.trim());
        bulkLoan.setDisburseMethod(DisbursementMethodEnum.ON_APPROVAL);
        bulkLoan.setDisbursementAccountSource(DisbursementAccountSourceEnum.CUSTOMER_REPAYMENT_ACCOUNT);
        bulkLoan.setRepaymentSource(RepaymentAccountSourceEnum.CUSTOMER_PRIMARY_ACCOUNT);
        bulkLoan.setIsDisburseNotificationReq(false);
        bulkLoan.setIsMoratoriumReq(false);
        bulkLoan.setEquityContribution(BigInteger.ZERO);
        bulkLoan.setInterestAccrualOption(InterestAccrualOptionEnum.ON_REQUEST_APPROVAL);
        bulkLoan.setStatus(LoanStatus.PENDING_APPROVAL);
        bulkLoan.setApplicationStage(LoanActivityState.INITIATED);

        if (LoanRepaymentPattern.BULLET.name().equals(bulkLoan.getRepaymentPattern()) && bulkLoan.getBulletType() == null) {
            bulkLoan.setBulletType(BulletType.NO_REPAYMENT);
        }

        // Set created date
        bulkLoan.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));

        return bulkLoan;
    }

    private String validateBulkLoanRequest(BulkLoanRequestModel loan, List<String> errors) {

        if (loan.getAcctNo() == null || loan.getAcctNo().trim().isEmpty()) {
            errors.add("Account number is required and must be numeric");
        }
        if (loan.getProductCode() == null || loan.getProductCode().trim().isEmpty()) {
            errors.add("Product Code is required");
        }
        if (loan.getPrincipal() == null || loan.getPrincipal().compareTo(BigDecimal.ZERO) <= 0) {
            errors.add("Principal amount is required and must be a positive number");
        }
        if (loan.getInterestRate() == null || loan.getInterestRate().compareTo(BigDecimal.ZERO) <= 0) {
            errors.add("Interest rate is required and must be a positive number");
        }
        if (loan.getTenorValue() == null || loan.getTenorValue() <= 0) {
            errors.add("Loan tenor value is required and must be a positive integer");
        }
        if (loan.getTenorPeriod() == null) {
            errors.add("Loan tenor period is required");
        }
        if (loan.getRepaymentPattern() == null) {
            errors.add("Repayment pattern is required");
        }
        if (loan.getRepaymentFrequency() == null) {
            errors.add("Repayment frequency is required");
        }
        if (loan.getDisburseAcct() == null || loan.getDisburseAcct().trim().isEmpty()) {
            errors.add("Disbursement account is required and must be numeric");
        }
        if (loan.getRepaymentAcct() == null || loan.getRepaymentAcct().trim().isEmpty()) {
            errors.add("Repayment account is required and must be numeric");
        }
        if (loan.getRelationshipOfficerCode() == null || loan.getRelationshipOfficerCode().trim().isEmpty()) {
            errors.add("DAO code is required");
        }
        return String.join("; ", errors);
    }

    private List<BulkLoanRequestModel> batchSaveBulkLoanRequests(List<BulkLoanRequestModel> bulkLoanRequests,
                                                                 String batchId,
                                                                 LoanTypesEnum loanType,
                                                                 String fileName, String fileId, String fileUrl, String uploadFileName) {
        int batchSize = bulkUploadProperties.getBatchSize();
        List<BulkLoanRequestModel> savedLoans = new ArrayList<>();

        // Get user profile for created by info
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String createdBy = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        String initiatorBranch = "HQ";
        if (userProfile.getBranch_code() != null && !userProfile.getBranch_code().isEmpty()) {
            initiatorBranch = CommonUtil.extractBranchCode(userProfile.getBranch_code().get(0));
        }
        final String resolvedInitiatorBranch = initiatorBranch == null ? "HQ" : initiatorBranch;

        // Set batchId and other common fields on all loan requests
        bulkLoanRequests.forEach(loan -> {
            loan.setBatchId(batchId);
            loan.setTenantId(userProfile.getTenant_id());
            loan.setCreatedBy(createdBy);
            loan.setCreatedById(userProfile.getId());
            loan.setInitiatorBranch(resolvedInitiatorBranch);
        });

        for (int i = 0; i < bulkLoanRequests.size(); i += batchSize) {
            int endIndex = Math.min(i + batchSize, bulkLoanRequests.size());
            List<BulkLoanRequestModel> batch = bulkLoanRequests.subList(i, endIndex);
            List<BulkLoanRequestModel> savedBatch = bulkLoanRequestRepository.saveAll(batch);
            savedLoans.addAll(savedBatch);
            log.debug("Saved batch {} of {}", (i / batchSize) + 1, (bulkLoanRequests.size() + batchSize - 1) / batchSize);
        }

        // Save bulk upload summary
        saveBulkUploadSummaryForBulkRequest(savedLoans, batchId, loanType, fileName, fileId, fileUrl, uploadFileName, createdBy, userProfile.getId());

        log.info("Successfully saved {} bulk loan request records", savedLoans.size());
        return savedLoans;
    }

    private void saveBulkUploadSummaryForBulkRequest(List<BulkLoanRequestModel> savedLoans, String batchId, LoanTypesEnum loanType,
                                                     String fileName, String fileId, String fileUrl, String uploadFileName, String createdBy,
                                                     UUID createdById) {
        int totalCount = savedLoans.size();
        int successfulCount = (int) savedLoans.stream()
                .filter(loan -> "PENDING".equals(loan.getStatus().name()))
                .count();
        int failedCount = totalCount - successfulCount;

        BigDecimal totalAmount = savedLoans.stream()
                .filter(loan -> loan.getPrincipal() != null)
                .map(BulkLoanRequestModel::getPrincipal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String status;
        if (successfulCount == 0) {
            status = BulkUploadStatus.FAILED.name();
        } else {
            status = BulkUploadStatus.VALIDATING.name();
        }

        Timestamp now = Timestamp.valueOf(LocalDateTime.now());

        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId(batchId);
        summary.setLoanBookingType(LoanBookingType.BOOKING);
        summary.setTotalCount(totalCount);
        summary.setSuccessfulCount(successfulCount);
        summary.setFailedCount(failedCount);
        summary.setTotalAmount(totalAmount);
        summary.setStatus(status);
        summary.setLoanType(loanType.name());
        summary.setFileName(fileName);
        summary.setFileId(fileId);
        summary.setFileUrl(fileUrl);
        summary.setUploadFileName(uploadFileName);
        summary.setCreatedBy(createdBy);
        summary.setCreatedById(createdById);
        summary.setDateCreated(now);
        summary.setDateUpdated(now);

        bulkLoanSummaryRepository.save(summary);
        log.info("Saved bulk upload summary: batchId={}, totalCount={}, successfulCount={}, failedCount={}, totalAmount={}, status={}, fileId={}, fileUrl={}",
                batchId, totalCount, successfulCount, failedCount, totalAmount, status, fileId, fileUrl);
    }

    private DocumentUploadResponse uploadFileToDocumentService(MultipartFile file) {
        try {
            log.info("Uploading bulk loan file to document management service: {}", file.getOriginalFilename());
            DocumentUploadResponse response = documentUploadClient.uploadDocument(
                    file,
                    "AWS_S3",
                    "Others",
                    "LOAN_MANAGEMENT",
                    ""
            );
            if (response != null && response.isSuccess()) {
                log.info("Successfully uploaded file to document service");
                return response;
            } else {
                String errorMessage = response != null ? response.getMessage() : "Unknown error";
                log.error("Document upload returned unsuccessful response: {}", errorMessage);
                throw new BadRequestException("Failed to upload file to document service: " + errorMessage);
            }
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to upload file to document service: {}", e.getMessage(), e);
            throw new BadRequestException("Failed to upload file to document service: " + e.getMessage());
        }
    }

    private List<LoanUploadModel> batchSave(List<LoanUploadModel> loanRequests, LoanTypesEnum loanType,
                                            String fileName, String fileId, String fileUrl, String uploadFileName) {
        int batchSize = bulkUploadProperties.getBatchSize();
        List<LoanUploadModel> savedLoans = new ArrayList<>();
        String batchId = UUID.randomUUID().toString();

        // Set batchId and uploadFileName on all loan requests
        loanRequests.forEach(loan -> {
            loan.setBatchId(batchId);
        });

        for (int i = 0; i < loanRequests.size(); i += batchSize) {
            int endIndex = Math.min(i + batchSize, loanRequests.size());
            List<LoanUploadModel> batch = loanRequests.subList(i, endIndex);
            List<LoanUploadModel> savedBatch = repository.saveAll(batch);
            savedLoans.addAll(savedBatch);
            log.debug("Saved batch {} of {}", (i / batchSize) + 1, (loanRequests.size() + batchSize - 1) / batchSize);
        }

        // Save bulk upload summary
        saveBulkUploadSummary(savedLoans, batchId, loanType, fileName, fileId, fileUrl, uploadFileName);

        log.info("Successfully saved {} loan upload records", savedLoans.size());
        return savedLoans;
    }

    private void saveBulkUploadSummary(List<LoanUploadModel> savedLoans, String batchId, LoanTypesEnum loanType, String fileName, String fileId, String fileUrl, String uploadFileName) {
        int totalCount = savedLoans.size();
        int successfulCount = (int) savedLoans.stream()
                .filter(loan -> "PENDING".equals(loan.getValidationStatus()))
                .count();
        int failedCount = totalCount - successfulCount;

        BigDecimal totalAmount = savedLoans.stream()
                .filter(loan -> loan.getPrincipal() != null)
                .map(loan -> BigDecimal.valueOf(loan.getPrincipal()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String status;
        if (successfulCount == 0) {
            status = BulkUploadStatus.FAILED.name();
        } else {
            status = BulkUploadStatus.VALIDATED.name();
        }

        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String createdBy = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId(batchId);
        summary.setTotalCount(totalCount);
        summary.setSuccessfulCount(successfulCount);
        summary.setFailedCount(failedCount);
        summary.setTotalAmount(totalAmount);
        summary.setStatus(status);
        summary.setLoanType(loanType.name());
        summary.setFileName(fileName);
        summary.setFileId(fileId);
        summary.setFileUrl(fileUrl);
        summary.setUploadFileName(uploadFileName);
        summary.setCreatedBy(createdBy);
        summary.setCreatedById(userProfile.getId());
        summary.setDateCreated(now);
        summary.setDateUpdated(now);

        bulkLoanSummaryRepository.save(summary);
        log.info("Saved bulk upload summary: batchId={}, totalCount={}, successfulCount={}, failedCount={}, totalAmount={}, status={}, fileId={}, fileUrl={}",
                batchId, totalCount, successfulCount, failedCount, totalAmount, status, fileId, fileUrl);
    }

    private void validateRequest(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File is empty, please populate your CSV file");
        }
        String filename = Objects.requireNonNull(file.getOriginalFilename());
        if (!filename.toLowerCase().endsWith(".csv")) {
            throw new IllegalArgumentException("Invalid file format. Please upload a .csv file");
        }
    }


    private List<LoanUploadModel> parseBulkUploadCsv(File tempFile, LoanTypesEnum loanType) {
        List<LoanUploadModel> loanRequests = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(tempFile))) {
            String line;
            Map<String, Integer> headerMap = null;
            int rowIndex = 0;

            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }

                // Parse CSV line (handle quoted values)
                String[] values = parseCsvLine(line);

                if (rowIndex == 0) {
                    // First row is headers
                    headerMap = createHeaderMap(values);
                    validateBulkUploadHeaders(headerMap, values);
                } else {
                    // Data rows
                    // Validate row length matches header count
                    int expectedColumnCount = headerMap.size();
                    if (values.length != expectedColumnCount) {
                        log.warn("Row {} has {} columns but expected {}. Skipping row.", rowIndex + 1, values.length, expectedColumnCount);
                        continue;
                    }

                    if (isEmptyBulkUploadRow(values, headerMap)) {
                        log.debug("Skipping empty row at index: {}", rowIndex);
                        continue;
                    }

                    LoanUploadModel loan = parseBulkUploadRow(values, headerMap);
                    loan.setLoanType(loanType.name());
                    String validationErrors = validateBulkUploadLoan(loan);
                    if (validationErrors.isEmpty()) {
                        loan.setValidationStatus("PENDING");
                        loan.setCreatedDate(Timestamp.valueOf(LocalDateTime.now()));
                        loanRequests.add(loan);
                        log.debug("Added bulk loan request for row {}: acctNo={}", rowIndex + 1, loan.getAcctNo());
                    } else {
                        loan.setValidationStatus("FAILED");
                        loan.setFailureReason(validationErrors);
                        loan.setCreatedDate(Timestamp.valueOf(LocalDateTime.now()));
                        loanRequests.add(loan);
                        log.warn("Added failed loan request at row {}: {}", rowIndex + 1, validationErrors);
                    }
                }
                rowIndex++;
            }

            if (rowIndex < 2) {
                throw new BadRequestException("CSV file must contain at least a header row and one data row");
            }
        } catch (IOException e) {
            log.error("Error processing bulk upload CSV file: {}", e.getMessage(), e);
            throw new BadRequestException("Error processing CSV file: " + e.getMessage());
        } finally {
            FileUtil.deleteTempFile(tempFile);
        }
        return loanRequests;
    }

    /**
     * Parses a CSV line, handling quoted values that may contain commas.
     */
    private String[] parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder currentValue = new StringBuilder();

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    // Escaped quote
                    currentValue.append('"');
                    i++; // Skip next quote
                } else {
                    // Toggle quote state
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                // End of field
                values.add(currentValue.toString().trim());
                currentValue = new StringBuilder();
            } else {
                currentValue.append(c);
            }
        }

        // Add the last field
        values.add(currentValue.toString().trim());

        return values.toArray(new String[0]);
    }

    private Map<String, Integer> createHeaderMap(String[] headers) {
        Map<String, Integer> headerMap = new HashMap<>();
        for (int i = 0; i < headers.length; i++) {
            if (headers[i] != null && !headers[i].trim().isEmpty()) {
                // Normalize header: trim, lowercase, and collapse multiple spaces to single space
                String normalizedHeader = headers[i].trim().toLowerCase().replaceAll("\\s+", " ");
                headerMap.put(normalizedHeader, i);
            }
        }
        return headerMap;
    }

    private void validateBulkUploadHeaders(Map<String, Integer> headerMap, String[] providedHeaders) {
        // Exact headers as expected (case-insensitive matching)
        String[] requiredHeaders = {
                "Account number", "Product code", "Loan purpose", "Principal amount",
                "Interest rate", "Loan tenor value", "Loan tenor period", "Repayment pattern", "Repayment frequency",
                "Disbursement account", "Repayment account", "DAO code"
        };

        List<String> missingHeaders = new ArrayList<>();
        for (String header : requiredHeaders) {
            String normalizedHeader = header.trim().toLowerCase();
            if (!headerMap.containsKey(normalizedHeader)) {
                missingHeaders.add(header.trim());
            }
        }

        if (!missingHeaders.isEmpty()) {
            // Get the provided headers as a list for the error message
            List<String> providedHeadersList = new ArrayList<>();
            for (String header : providedHeaders) {
                if (header != null && !header.trim().isEmpty()) {
                    providedHeadersList.add(header.trim());
                }
            }
            String providedHeadersStr = String.join(", ", providedHeadersList);

            throw new BadRequestException("Missing required headers: " + String.join(", ", missingHeaders) +
                    ". Provided headers: [" + providedHeadersStr + "]. Expected headers: Account number, Product Code, Loan purpose, Principal amount, Interest rate, Loan tenor value, Loan tenor period, Repayment pattern, Repayment frequency, Disbursement account, Repayment account, DAO code");
        }

        // Validate expected number of columns
        int expectedColumnCount = requiredHeaders.length;
        if (headerMap.size() != expectedColumnCount) {
            // Get the provided headers as a list for the error message
            List<String> providedHeadersList = new ArrayList<>();
            for (String header : providedHeaders) {
                if (header != null && !header.trim().isEmpty()) {
                    providedHeadersList.add(header.trim());
                }
            }
            String providedHeadersStr = String.join(", ", providedHeadersList);

            throw new BadRequestException(String.format(
                    "Invalid number of columns. Expected %d columns but found %d. Provided headers: [%s]. Please ensure the CSV has exactly these headers: Account number, Customer id, Loan product, Loan purpose, Principal amount, Interest rate, Loan tenor value, Loan tenor period, Repayment pattern, Repayment frequency, Disbursement account, Repayment account, Relationship officer id, Relationship officer name, Relationship officer email",
                    expectedColumnCount, headerMap.size(), providedHeadersStr));
        }
    }

    private LoanUploadModel parseBulkUploadRow(String[] values, Map<String, Integer> headerMap) {
        LoanUploadModel loan = new LoanUploadModel();

        // Account number -> acct_no (must be numeric)
        String acctNo = getValueByHeader(values, headerMap, "Account number");
        if (acctNo != null && !acctNo.trim().isEmpty() && acctNo.trim().matches("\\d+")) {
            loan.setAcctNo(acctNo.trim());
        }

        // Loan product -> product_id (will need to be resolved later, for now set as null)
        String loanProduct = getValueByHeader(values, headerMap, "Product code");
        assert loanProduct != null;
        loan.setProductId(UUID.fromString(loanProduct));
        // Product ID lookup would be done later in processing

        // Loan purpose -> product_purpose
        String loanPurpose = getValueByHeader(values, headerMap, "Loan purpose");
        loan.setProductPurpose(loanPurpose);

        // Principal amount -> principal (must be numeric)
        String principalStr = getValueByHeader(values, headerMap, "Principal amount");
        if (principalStr != null && !principalStr.trim().isEmpty() && principalStr.trim().matches("\\d+(\\.\\d+)?")) {
            loan.setPrincipal(LoanUploadUtil.parseDouble(principalStr));
        }

        // Interest rate -> interest_rate (must be numeric)
        String interestRateStr = getValueByHeader(values, headerMap, "Interest rate");
        if (interestRateStr != null && !interestRateStr.trim().isEmpty() && interestRateStr.trim().matches("\\d+(\\.\\d+)?")) {
            loan.setInterestRate(LoanUploadUtil.parseDouble(interestRateStr));
        }

        // Loan tenor value -> tenor_value
        String loanTenorValue = getValueByHeader(values, headerMap, "Loan tenor value");
        if (loanTenorValue != null && !loanTenorValue.trim().isEmpty()) {
            try {
                loan.setTenorValue(Integer.parseInt(loanTenorValue.trim()));
            } catch (NumberFormatException e) {
                log.warn("Unable to parse tenor value from: {}", loanTenorValue);
            }
        }

        // Loan tenor period -> tenor_period
        String loanTenorPeriod = getValueByHeader(values, headerMap, "Loan tenor period");
        if (loanTenorPeriod != null && !loanTenorPeriod.trim().isEmpty()) {
            String normalizedPeriod = loanTenorPeriod.trim().toUpperCase();
            if (normalizedPeriod.contains("MONTH")) {
                loan.setTenorPeriod(LoanTenorPeriod.MONTHS.name());
            } else if (normalizedPeriod.contains("YEAR")) {
                loan.setTenorPeriod(LoanTenorPeriod.YEARS.name());
            } else if (normalizedPeriod.contains("WEEK")) {
                loan.setTenorPeriod(LoanTenorPeriod.WEEKS.name());
            } else if (normalizedPeriod.contains("DAY")) {
                loan.setTenorPeriod(LoanTenorPeriod.DAYS.name());
            } else if (normalizedPeriod.contains("HOUR")) {
                loan.setTenorPeriod(LoanTenorPeriod.HOURS.name());
            } else {
                loan.setTenorPeriod(normalizedPeriod);
            }
        }

        // Repayment pattern -> repayment_pattern
        String repaymentPattern = getValueByHeader(values, headerMap, "Repayment pattern");
        if (repaymentPattern != null && !repaymentPattern.trim().isEmpty()) {
            String normalizedPattern = repaymentPattern.trim().toUpperCase().replace(" ", "_").replace("-", "_");
            if (normalizedPattern.contains("REDUCING") || normalizedPattern.contains("BALANCE")) {
                loan.setRepaymentPattern(LoanRepaymentPattern.REDUCING_BALANCE.name());
            } else if (normalizedPattern.contains("FIXED")) {
                loan.setRepaymentPattern(LoanRepaymentPattern.FIXED.name());
            } else if (normalizedPattern.contains("BULLET")) {
                loan.setRepaymentPattern(LoanRepaymentPattern.BULLET.name());
            } else if (normalizedPattern.contains("EQUAL") || normalizedPattern.contains("PRINCIPAL")) {
                loan.setRepaymentPattern(LoanRepaymentPattern.EQUAL_PRINCIPAL.name());
            } else {
                loan.setRepaymentPattern(normalizedPattern);
            }
        }

        // Repayment frequency -> repayment_frequency
        String repaymentFrequency = getValueByHeader(values, headerMap, "Repayment frequency");
        if (repaymentFrequency != null && !repaymentFrequency.trim().isEmpty()) {
            String normalizedFrequency = repaymentFrequency.trim().toUpperCase().replace(" ", "_").replace("-", "_");
            if (normalizedFrequency.contains("DAILY") || normalizedFrequency.contains("DAY")) {
                loan.setRepaymentFrequency(LoanRepaymentFrequency.DAILY.name());
            } else if (normalizedFrequency.contains("WEEKLY") || normalizedFrequency.contains("WEEK")) {
                loan.setRepaymentFrequency(LoanRepaymentFrequency.WEEKLY.name());
            } else if (normalizedFrequency.contains("MONTHLY") || normalizedFrequency.contains("MONTH")) {
                loan.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY.name());
            } else if (normalizedFrequency.contains("QUARTERLY") || normalizedFrequency.contains("QUARTER")) {
                loan.setRepaymentFrequency(LoanRepaymentFrequency.QUARTERLY.name());
            } else if (normalizedFrequency.contains("BI_ANNUAL") || normalizedFrequency.contains("BIANNUAL") || normalizedFrequency.contains("SEMI_ANNUAL")) {
                loan.setRepaymentFrequency(LoanRepaymentFrequency.BI_ANNUALLY.name());
            } else if (normalizedFrequency.contains("ANNUAL") || normalizedFrequency.contains("YEAR")) {
                loan.setRepaymentFrequency(LoanRepaymentFrequency.ANNUALLY.name());
            } else if (normalizedFrequency.contains("CUSTOM")) {
                loan.setRepaymentFrequency(LoanRepaymentFrequency.CUSTOM.name());
            } else {
                loan.setRepaymentFrequency(normalizedFrequency);
            }
        }

        // Disbursement account -> disburse_acct (must be numeric)
        String disburseAcct = getValueByHeader(values, headerMap, "Disbursement account");
        if (disburseAcct != null && !disburseAcct.trim().isEmpty() && disburseAcct.trim().matches("\\d+")) {
            loan.setDisburseAcct(disburseAcct.trim());
        }

        // Repayment account -> repayment_acct (must be numeric)
        String repaymentAcct = getValueByHeader(values, headerMap, "Repayment account");
        if (repaymentAcct != null && !repaymentAcct.trim().isEmpty() && repaymentAcct.trim().matches("\\d+")) {
            loan.setRepaymentAcct(repaymentAcct.trim());
        }

        // Relationship officer id -> relationship_officer
        String relationshipOfficerIdStr = getValueByHeader(values, headerMap, "Relationship officer id");
        loan.setRelationshipOfficer(LoanUploadUtil.parseUUID(relationshipOfficerIdStr));

        // Relationship officer name -> relationship_officer_name
        String relationshipOfficerName = getValueByHeader(values, headerMap, "Relationship officer name");
        loan.setRelationshipOfficerName(relationshipOfficerName);

        // Relationship officer email -> relationship_officer_email (must be valid email)
        String relationshipOfficerEmail = getValueByHeader(values, headerMap, "Relationship officer email");
        if (relationshipOfficerEmail != null && !relationshipOfficerEmail.trim().isEmpty() && isValidEmail(relationshipOfficerEmail.trim())) {
            loan.setRelationshipOfficerEmail(relationshipOfficerEmail.trim());
        }

        // Set default values for bulk upload
        loan.setDisburseMethod(DisbursementMethodEnum.ON_APPROVAL.name());
        loan.setDisbursementAccountSource(DisbursementAccountSourceEnum.CUSTOMER_REPAYMENT_ACCOUNT.name());
        loan.setRepaymentSource(RepaymentAccountSourceEnum.CUSTOMER_PRIMARY_ACCOUNT.name());
        loan.setIsDisburseNotReq(false);
        loan.setIsMoratoriumReq(false);
        loan.setEquityContribution(0);
        loan.setInterestAccrualOption(InterestAccrualOptionEnum.ON_REQUEST_APPROVAL.name());
        loan.setBulletType("");
        loan.setLoanUploadType(LoanUploadType.LOAN_UPLOAD.name());

        // Set created date
        loan.setCreatedDate(Timestamp.valueOf(LocalDateTime.now()));

        return loan;
    }

    private String getValueByHeader(String[] values, Map<String, Integer> headerMap, String headerName) {
        // Normalize header name for lookup (trim and lowercase)
        String normalizedHeader = headerName.trim().toLowerCase();
        Integer columnIndex = headerMap.get(normalizedHeader);
        if (columnIndex != null && columnIndex < values.length) {
            String value = values[columnIndex];
            return value != null ? value.trim() : null;
        }
        return null;
    }

    private void parseTenor(String tenorStr, LoanUploadModel loan) {
        if (tenorStr == null || tenorStr.trim().isEmpty()) {
            return;
        }

        tenorStr = tenorStr.trim().toLowerCase();

        // Parse formats like "6months", "6 months", "12months", etc.
        String[] parts = tenorStr.split("\\s+");
        if (parts.length == 0) {
            return;
        }

        // Extract number
        String numberPart = parts[0].replaceAll("[^0-9]", "");
        if (numberPart.isEmpty()) {
            return;
        }

        try {
            int value = Integer.parseInt(numberPart);
            loan.setTenorValue(value);

            // Determine period
            String periodPart = tenorStr.replaceAll("[0-9\\s]", "").toLowerCase();
            if (periodPart.contains("month")) {
                loan.setTenorPeriod("MONTHS");
            } else if (periodPart.contains("year")) {
                loan.setTenorPeriod("YEARS");
            } else if (periodPart.contains("week")) {
                loan.setTenorPeriod("WEEKS");
            } else if (periodPart.contains("day")) {
                loan.setTenorPeriod("DAYS");
            } else {
                // Default to months if not specified
                loan.setTenorPeriod("MONTHS");
            }
        } catch (NumberFormatException e) {
            log.warn("Unable to parse tenor value from: {}", tenorStr);
        }
    }

    private boolean isEmptyBulkUploadRow(String[] values, Map<String, Integer> headerMap) {
        // Check if account number is empty (main identifier)
        String acctNo = getValueByHeader(values, headerMap, "Account number");
        return acctNo == null || acctNo.trim().isEmpty();
    }

    private String validateBulkUploadLoan(LoanUploadModel loan) {
        List<String> errors = new ArrayList<>();

        if (loan.getAcctNo() == null || loan.getAcctNo().trim().isEmpty()) {
            errors.add("Account number is required and must be numeric");
        }
        if (loan.getCustomerId() == null) {
            errors.add("Customer id is required and must be a valid UUID");
        }
        if (loan.getProductId() == null) {
            errors.add("Product Code is required and must be a valid UUID");
        }
        if (loan.getPrincipal() == null || loan.getPrincipal() <= 0) {
            errors.add("Principal amount is required and must be a positive number");
        }
        if (loan.getInterestRate() == null || loan.getInterestRate() <= 0) {
            errors.add("Interest rate is required and must be a positive number");
        }
        if (loan.getTenorValue() == null || loan.getTenorValue() <= 0) {
            errors.add("Loan tenor value is required and must be a positive integer");
        }
        if (loan.getTenorPeriod() == null || loan.getTenorPeriod().trim().isEmpty()) {
            errors.add("Loan tenor period is required");
        }
        if (loan.getRepaymentPattern() == null || loan.getRepaymentPattern().trim().isEmpty()) {
            errors.add("Repayment pattern is required");
        }
        if (loan.getRepaymentFrequency() == null || loan.getRepaymentFrequency().trim().isEmpty()) {
            errors.add("Repayment frequency is required");
        }
        if (loan.getDisburseAcct() == null || loan.getDisburseAcct().trim().isEmpty()) {
            errors.add("Disbursement account is required and must be numeric");
        }
        if (loan.getRepaymentAcct() == null || loan.getRepaymentAcct().trim().isEmpty()) {
            errors.add("Repayment account is required and must be numeric");
        }
        if (loan.getRelationshipOfficer() == null) {
            errors.add("Relationship officer id is required and must be a valid UUID");
        }
        if (loan.getRelationshipOfficerName() == null || loan.getRelationshipOfficerName().trim().isEmpty()) {
            errors.add("Relationship officer name is required");
        }
        if (loan.getRelationshipOfficerEmail() == null || loan.getRelationshipOfficerEmail().trim().isEmpty()) {
            errors.add("Relationship officer email is required and must be a valid email");
        }

        return String.join("; ", errors);
    }

    private boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        String emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
        return email.trim().matches(emailRegex);
    }

    /**
     * Process bulk loan review - updates the status to PENDING_APPROVAL for all VALIDATED loans in the batch.
     * This method is non-blocking and triggers async processing in the background.
     *
     * @param batchId The batch ID to review
     * @param comment Optional reviewer comment
     * @return BulkLoanApprovalResponse with review initiation status
     */
    public BulkLoanApprovalResponse processBulkLoanReview(String batchId, String comment) {
        log.info("Initiating bulk loan review for batchId: {}", batchId);

        bulkLoanSummaryRepository.findByBatchIdAndStatus(batchId, BulkUploadStatus.VALIDATED.name())
                .orElseThrow(() -> new BadRequestException("Batch not found or not in VALIDATED status. Batch ID: " + batchId));

        long validatedCount = bulkLoanRequestRepository.countByBatchIdAndStatus(batchId, LoanStatus.SUCCESSFUL);

        if (validatedCount == 0) {
            log.error("No validated bulk loan requests found for batchId: {}", batchId);
            throw new BadRequestException("No validated bulk loan requests found for this batch. Batch ID: " + batchId);
        }

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        boolean isSuperUser = Boolean.TRUE.equals(userProfile.getIs_superuser());
        try {
            bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    batchId,
                    comment,
                    userProfile,
                    isSuperUser
            );
            log.info("Async review processing initiated for batchId: {} with {} validated loans, isSuperUser: {}", batchId, validatedCount, isSuperUser);
        } catch (Exception e) {
            log.error("Failed to initiate async review processing for batchId {}: {}", batchId, e.getMessage(), e);
            throw new BadRequestException("Failed to initiate review processing: " + e.getMessage());
        }

        String message = String.format("Review initiated for %d bulk loan requests. Processing in background.", validatedCount);

        log.info("Bulk loan review initiated for batchId {}: {}", batchId, message);

        return BulkLoanApprovalResponse.builder()
                .batchId(batchId)
                .totalCount((int) validatedCount)
                .approvedCount(0)
                .failedCount(0)
                .message(message)
                .build();
    }

    public BulkLoanApprovalResponse processBulkLoanApproval(String batchId, String status, String comment) {
        log.info("Processing bulk loan approval for batchId: {}, status: {}, comment: {}", batchId, status, comment);

        BulkLoanSummaryModel summary = bulkLoanSummaryRepository.findByBatchIdAndStatus(batchId, BulkUploadStatus.PENDING_APPROVAL.name())
                .orElseThrow(() -> new BadRequestException("Batch not found or not in PENDING_APPROVAL status. Batch ID: " + batchId));

        List<BulkLoanRequestModel> bulkLoanRequests = bulkLoanRequestRepository.findByBatchIdAndStatus(batchId, LoanStatus.PENDING_APPROVAL);

        if (bulkLoanRequests.isEmpty()) {
            log.info("No pending bulk loan requests found for batchId: {}", batchId);
            return BulkLoanApprovalResponse.builder()
                    .batchId(batchId)
                    .totalCount(0)
                    .approvedCount(0)
                    .failedCount(0)
                    .message("No pending bulk loan requests found for this batch")
                    .build();
        }

        String accessToken = systemUserAuthenticationService.getSystemUserToken();
        TokenContextHolder.setSystemToken(accessToken);
        try {
            UserProfileDto currentUserProfile = CommonUtil.getCurrentUserProfile();
            String reviewerName = String.format("%s %s", currentUserProfile.getFirstname(), currentUserProfile.getLastname());

            int approvedCount = 0;
            int failedCount = 0;
            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error retrieving business date");
            }
            LocalDate businessDate = LocalDate.parse(businessData.getDate());
            summary.setReviewedBy(reviewerName);
            summary.setReviewedById(currentUserProfile.getId());
            summary.setReviewedDate(Timestamp.valueOf(LocalDateTime.now()));
            if ("APPROVE".equalsIgnoreCase(status)) {
                for (BulkLoanRequestModel bulkLoanRequest : bulkLoanRequests) {
                    try {
                        bulkLoanProcessorAsync.processBulkLoanApproval(bulkLoanRequest, currentUserProfile, comment, businessDate);
                        approvedCount++;
                        log.info("Successfully approved bulk loan request: {}", bulkLoanRequest.getRequestId());
                    } catch (Exception e) {
                        failedCount++;
                        log.error("Failed to approve bulk loan request {}: {}", bulkLoanRequest.getRequestId(), e.getMessage(), e);
                    }
                }

                // Update summary status
                if (failedCount == 0) {
                    summary.setStatus(BulkUploadStatus.APPROVED.name());
                } else if (approvedCount == 0) {
                    summary.setStatus(BulkUploadStatus.FAILED.name());
                }

            } else if ("REJECT".equalsIgnoreCase(status)) {
                for (BulkLoanRequestModel bulkLoanRequest : bulkLoanRequests) {
                    bulkLoanRequest.setStatus(LoanStatus.CLOSED_REJECTED);
                    bulkLoanRequest.setFailureReason(comment != null && !comment.trim().isEmpty()
                            ? comment : "Bulk loan request rejected");
                    bulkLoanRequestRepository.save(bulkLoanRequest);
                    failedCount++;
                }
                summary.setStatus(BulkUploadStatus.REJECTED.name());
            } else {
                throw new BadRequestException("Invalid status. Must be APPROVE or REJECT");
            }

            summary.setSuccessfulCount(approvedCount);
            summary.setFailedCount(failedCount);
            summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
            bulkLoanSummaryRepository.save(summary);

            String message = String.format("Processed %d bulk loan requests: %d approved, %d failed",
                    bulkLoanRequests.size(), approvedCount, failedCount);

            log.info("Bulk loan approval completed for batchId {}: {}", batchId, message);

            return BulkLoanApprovalResponse.builder()
                    .batchId(batchId)
                    .totalCount(bulkLoanRequests.size())
                    .approvedCount(approvedCount)
                    .failedCount(failedCount)
                    .message(message)
                    .reviewedBy(summary.getReviewedBy())
                    .reviewedById(summary.getReviewedById())
                    .reviewedDate(summary.getReviewedDate())
                    .build();
        } finally {
            TokenContextHolder.clear();
        }
    }

    /**
     * Search and retrieve bulk upload summaries with pagination.
     *
     * @param criteria Search criteria including status filter
     * @param pageable Pagination information
     * @return BulkLoanPageResponse containing paginated bulk upload summaries
     */
    public BulkLoanPageResponse searchBulkLoanRequests(BulkLoanSearchCriteria criteria, Pageable pageable) {
        if (criteria == null) {
            criteria = BulkLoanSearchCriteria.builder().isDeleted(false).build();
        } else if (criteria.getIsDeleted() == null) {
            criteria.setIsDeleted(false);
        }

        log.info("Searching bulk upload summaries with page={}, size={}, statuses={}",
                pageable.getPageNumber(), pageable.getPageSize(),
                criteria != null && criteria.getStatuses() != null ? criteria.getStatuses() : "none");

        Specification<BulkLoanSummaryModel> spec = createSpecification(criteria);
        Page<BulkLoanSummaryModel> results = bulkLoanSummaryRepository.findAll(spec, pageable);

        log.info("Found {} bulk upload summaries", results.getTotalElements());

        return BulkLoanPageResponse.builder()
                .items(results)
                .build();
    }

    /**
     * Merges {@code status} and {@code statuses} into one {@code IN} filter on {@code lm_bulk_loan_booking.lm_status}.
     * Maps {@code CLOSED_REJECTED} to batch-level {@code REJECTED}.
     */
    private List<String> resolveSummaryStatusFilter(BulkLoanSearchCriteria criteria) {
        List<String> raw = new ArrayList<>();
        if (criteria.getStatuses() != null) {
            for (String s : criteria.getStatuses()) {
                if (s != null && !s.trim().isEmpty()) {
                    raw.add(s.trim());
                }
            }
        }
        if (criteria.getStatus() != null && !criteria.getStatus().trim().isEmpty()) {
            raw.add(criteria.getStatus().trim());
        }
        if (raw.isEmpty()) {
            return List.of();
        }

        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String s : raw) {
            normalized.add(normalizeBulkSummaryStatusToken(s));
        }
        return new ArrayList<>(normalized);
    }

    private String normalizeBulkSummaryStatusToken(String value) {
        String v = value.trim().toUpperCase();
        if ("CLOSED_REJECTED".equals(v)) {
            return BulkUploadStatus.REJECTED.name();
        }
        return v;
    }

    private Specification<BulkLoanSummaryModel> createSpecification(BulkLoanSearchCriteria criteria) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (criteria.getId() != null) {
                predicates.add(criteriaBuilder.equal(root.get("id"), criteria.getId()));
            }

            if (criteria.getBatchId() != null && !criteria.getBatchId().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("batchId"), criteria.getBatchId().trim()));
            }

            List<String> summaryStatuses = resolveSummaryStatusFilter(criteria);
            if (!summaryStatuses.isEmpty()) {
                predicates.add(root.get("status").in(summaryStatuses));
            }

            if (criteria.getTotalCount() != null) {
                predicates.add(criteriaBuilder.equal(root.get("totalCount"), criteria.getTotalCount()));
            }

            if (criteria.getSuccessfulCount() != null) {
                predicates.add(criteriaBuilder.equal(root.get("successfulCount"), criteria.getSuccessfulCount()));
            }

            if (criteria.getFailedCount() != null) {
                predicates.add(criteriaBuilder.equal(root.get("failedCount"), criteria.getFailedCount()));
            }

            if (criteria.getTotalAmount() != null) {
                predicates.add(criteriaBuilder.equal(root.get("totalAmount"), criteria.getTotalAmount()));
            }

            if (criteria.getLoanType() != null && !criteria.getLoanType().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("loanType")),
                        criteria.getLoanType().toLowerCase().trim()
                ));
            }

            if (criteria.getLoanBookingType() != null) {
                predicates.add(criteriaBuilder.equal(root.get("loanBookingType"), criteria.getLoanBookingType()));
            }

            if (criteria.getFileName() != null && !criteria.getFileName().trim().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("fileName")),
                        "%" + criteria.getFileName().toLowerCase().trim() + "%"
                ));
            }

            if (criteria.getFileId() != null && !criteria.getFileId().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("fileId"), criteria.getFileId().trim()));
            }

            if (criteria.getFileUrl() != null && !criteria.getFileUrl().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("fileUrl"), criteria.getFileUrl().trim()));
            }

            if (criteria.getUploadFileName() != null && !criteria.getUploadFileName().trim().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("uploadFileName")),
                        "%" + criteria.getUploadFileName().toLowerCase().trim() + "%"
                ));
            }

            if (criteria.getCreatedBy() != null && !criteria.getCreatedBy().trim().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("createdBy")),
                        "%" + criteria.getCreatedBy().toLowerCase().trim() + "%"
                ));
            }

            if (criteria.getCreatedAtFrom() != null) {
                Timestamp startOfDay = Timestamp.valueOf(criteria.getCreatedAtFrom().atStartOfDay());
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("dateCreated"), startOfDay));
            }

            if (criteria.getCreatedAtTo() != null) {
                Timestamp endOfDay = Timestamp.valueOf(criteria.getCreatedAtTo().atTime(LocalTime.MAX));
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("dateCreated"), endOfDay));
            }

            if (criteria.getUpdatedAtFrom() != null) {
                Timestamp startOfDay = Timestamp.valueOf(criteria.getUpdatedAtFrom().atStartOfDay());
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("dateUpdated"), startOfDay));
            }

            if (criteria.getUpdatedAtTo() != null) {
                Timestamp endOfDay = Timestamp.valueOf(criteria.getUpdatedAtTo().atTime(LocalTime.MAX));
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("dateUpdated"), endOfDay));
            }

            if (criteria.getLastModifiedById() != null) {
                predicates.add(criteriaBuilder.equal(root.get("lastModifiedById"), criteria.getLastModifiedById()));
            }

            if (criteria.getLastModifiedBy() != null && !criteria.getLastModifiedBy().trim().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("lastModifiedBy")),
                        "%" + criteria.getLastModifiedBy().toLowerCase().trim() + "%"
                ));
            }

            if (criteria.getLastModifiedDateFrom() != null) {
                Timestamp startOfDay = Timestamp.valueOf(criteria.getLastModifiedDateFrom().atStartOfDay());
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("lastModifiedDate"), startOfDay));
            }

            if (criteria.getLastModifiedDateTo() != null) {
                Timestamp endOfDay = Timestamp.valueOf(criteria.getLastModifiedDateTo().atTime(LocalTime.MAX));
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("lastModifiedDate"), endOfDay));
            }

            if (criteria.getReviewedBy() != null && !criteria.getReviewedBy().trim().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("reviewedBy")),
                        "%" + criteria.getReviewedBy().toLowerCase().trim() + "%"
                ));
            }

            if (criteria.getReviewerBranch() != null && !criteria.getReviewerBranch().trim().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("reviewerBranch")),
                        "%" + criteria.getReviewerBranch().toLowerCase().trim() + "%"
                ));
            }

            if (criteria.getReviewedById() != null) {
                predicates.add(criteriaBuilder.equal(root.get("reviewedById"), criteria.getReviewedById()));
            }

            if (criteria.getReviewedDateFrom() != null) {
                Timestamp startOfDay = Timestamp.valueOf(criteria.getReviewedDateFrom().atStartOfDay());
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("reviewedDate"), startOfDay));
            }

            if (criteria.getReviewedDateTo() != null) {
                Timestamp endOfDay = Timestamp.valueOf(criteria.getReviewedDateTo().atTime(LocalTime.MAX));
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("reviewedDate"), endOfDay));
            }

            if (criteria.getIsDeleted() != null) {
                predicates.add(criteriaBuilder.equal(root.get("isDeleted"), criteria.getIsDeleted()));
            }

            // Add ordering
            query.orderBy(criteriaBuilder.desc(root.get("dateCreated")));

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    private boolean hasAnySummaryFilter(BulkLoanSearchCriteria criteria) {
        return (criteria.getId() != null)
                || (criteria.getBatchId() != null && !criteria.getBatchId().trim().isEmpty())
                || (criteria.getStatuses() != null && !criteria.getStatuses().isEmpty())
                || (criteria.getStatus() != null)
                || (criteria.getTotalCount() != null)
                || (criteria.getSuccessfulCount() != null)
                || (criteria.getFailedCount() != null)
                || (criteria.getTotalAmount() != null)
                || (criteria.getLoanType() != null && !criteria.getLoanType().trim().isEmpty())
                || (criteria.getLoanBookingType() != null)
                || (criteria.getFileName() != null && !criteria.getFileName().trim().isEmpty())
                || (criteria.getFileId() != null && !criteria.getFileId().trim().isEmpty())
                || (criteria.getFileUrl() != null && !criteria.getFileUrl().trim().isEmpty())
                || (criteria.getUploadFileName() != null && !criteria.getUploadFileName().trim().isEmpty())
                || (criteria.getCreatedBy() != null && !criteria.getCreatedBy().trim().isEmpty())
                || (criteria.getCreatedAtFrom() != null)
                || (criteria.getCreatedAtTo() != null)
                || (criteria.getUpdatedAtFrom() != null)
                || (criteria.getUpdatedAtTo() != null)
                || (criteria.getLastModifiedById() != null)
                || (criteria.getLastModifiedBy() != null && !criteria.getLastModifiedBy().trim().isEmpty())
                || (criteria.getLastModifiedDateFrom() != null)
                || (criteria.getLastModifiedDateTo() != null)
                || (criteria.getReviewedBy() != null && !criteria.getReviewedBy().trim().isEmpty())
                || (criteria.getReviewerBranch() != null && !criteria.getReviewerBranch().trim().isEmpty())
                || (criteria.getReviewedById() != null)
                || (criteria.getReviewedDateFrom() != null)
                || (criteria.getReviewedDateTo() != null);
    }

    /**
     * Get a bulk loan request by ID.
     *
     * @param requestId The UUID of the bulk loan request
     * @return BulkLoanRequestModel if found
     * @throws BadRequestException if not found
     */
    public BulkLoanRequestModel getBulkLoanRequestById(UUID requestId) {
        return bulkLoanRequestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Bulk loan request not found with ID: " + requestId));
    }

    /**
     * Get batch details including summary and all items in the batch.
     * @return BulkLoanBatchResponse containing summary and items
     * @throws BadRequestException if batch not found
     */
    public BulkLoanBatchResponse getBatchByBatchId(BulkLoanSearchCriteria searchCriteria, boolean includeDeleted) {
        String batchId = searchCriteria.getBatchId();
        log.info("Retrieving batch details for batchId: {}, includeDeleted: {}, filters: statuses={}, customerId={}, accountNumber={}, productName={}",
                batchId, includeDeleted, searchCriteria.getStatuses(), searchCriteria.getCustomerId(),
                searchCriteria.getAccountNumber(), searchCriteria.getProductName());

        // Get the batch summary
        BulkLoanSummaryModel summary = bulkLoanSummaryRepository.findByBatchId(batchId)
                .orElseThrow(() -> new BadRequestException("Batch not found with ID: " + batchId));

        // Get all items in the batch using Specification for filtering
        List<BulkLoanRequestModel> items;

        // Build specification with filters
        Specification<BulkLoanRequestModel> spec = BulkLoanRequestSpecification.withSearchCriteria(searchCriteria);

        // Add isDeleted filter
        if (!includeDeleted) {
            spec = spec.and((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("isDeleted"), false));
        }

        items = bulkLoanRequestRepository.findAll(spec);

        log.info("Found batch with {} items for batchId: {} after applying filters", items.size(), batchId);

        return BulkLoanBatchResponse.builder()
                .summary(BulkLoanBatchResponse.BatchSummary.fromEntity(summary))
                .items(items)
                .build();
    }

    /**
     * Soft delete one or more bulk loan requests by setting isDeleted to true.
     *
     * @param requestIds List of UUIDs of the bulk loan requests to delete
     * @return The number of requests successfully deleted
     * @throws BadRequestException if no valid request IDs are provided
     */
    public int deleteBulkLoanRequests(List<UUID> requestIds) {
        if (requestIds == null || requestIds.isEmpty()) {
            throw new BadRequestException("No request IDs provided for deletion");
        }

        log.info("Soft deleting {} bulk loan request(s)", requestIds.size());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        List<BulkLoanRequestModel> requests = bulkLoanRequestRepository.findByRequestIdIn(requestIds);

        if (requests.isEmpty()) {
            throw new BadRequestException("No bulk loan requests found with the provided IDs");
        }

        for (BulkLoanRequestModel request : requests) {
            if (!Objects.equals(request.getCreatedById(), userProfile.getId())) {
                throw new BadRequestException("Deletion denied! You cannot delete a loan that you did not initiate.");
            }
            request.setIsDeleted(true);
            request.setRequestStatus(RequestStatusEnum.INACTIVE);
            request.setDeleteBy(userProfile.getUsername());
            request.setDeletedById(userProfile.getId());
            request.setDeletedDate(getCurrentTimestamp());
            request.setApplicationStage(LoanActivityState.DELETED);
            request.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            request.setLastModifiedById(userProfile.getId());
            request.setLastModifiedDate(getCurrentTimestamp());
            request.setIsLoanRequest(true);
            request.setIsLoanRecord(false);
        }

        bulkLoanRequestRepository.saveAll(requests);

        for (BulkLoanRequestModel request : requests) {
            if (request.getBatchId() == null) {
                continue;
            }
            bulkLoanSummaryRepository.findByBatchId(request.getBatchId()).ifPresent(summary -> {
                summary.setTotalCount(Math.max(0, summary.getTotalCount() - 1));
                if (LoanStatus.FAILED == request.getStatus() || LoanStatus.CLOSED_REJECTED == request.getStatus()) {
                    summary.setFailedCount(Math.max(0, summary.getFailedCount() - 1));
                } else {
                    summary.setSuccessfulCount(Math.max(0, summary.getSuccessfulCount() - 1));
                }
                summary.setDateUpdated(getCurrentTimestamp());
                bulkLoanSummaryRepository.save(summary);
            });
        }

        log.info("Successfully soft deleted {} bulk loan request(s)", requests.size());

        return requests.size();
    }

    /**
     * Soft delete one or more bulk loan summaries and all associated requests.
     * Only summaries that are NOT in APPROVED or REJECTED status can be deleted.
     * Also populates audit fields: deletedDate, deletedById, and deletedBy.
     *
     * @param batchIds List of batch IDs of the bulk loan summaries to delete
     * @return The number of summaries successfully deleted
     * @throws BadRequestException if no valid batch IDs are provided or if any summary is in APPROVED/REJECTED status
     */
    public int deleteBulkLoanSummaries(List<String> batchIds) {
        if (batchIds == null || batchIds.isEmpty()) {
            throw new BadRequestException("No batch IDs provided for deletion");
        }

        log.info("Soft deleting {} bulk loan summar(ies)", batchIds.size());

        // Get current user information for audit trail
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String deletedByName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

        List<BulkLoanSummaryModel> summaries = bulkLoanSummaryRepository.findByBatchIdIn(batchIds);

        if (summaries.isEmpty()) {
            throw new BadRequestException("No bulk loan summaries found with the provided batch IDs");
        }

        // Validate that none of the summaries are in APPROVED or REJECTED status
        List<String> invalidBatchIds = new ArrayList<>();
        for (BulkLoanSummaryModel summary : summaries) {
            if (BulkUploadStatus.APPROVED.name().equals(summary.getStatus()) ||
                    BulkUploadStatus.REJECTED.name().equals(summary.getStatus())) {
                invalidBatchIds.add(summary.getBatchId());
            }
        }

        if (!invalidBatchIds.isEmpty()) {
            throw new BadRequestException(
                    String.format("Cannot delete summaries in APPROVED or REJECTED status. Invalid batch IDs: %s",
                            String.join(", ", invalidBatchIds))
            );
        }

        // Ensure requester owns all selected summaries.
        for (BulkLoanSummaryModel summary : summaries) {
            if (!Objects.equals(summary.getCreatedById(), userProfile.getId())) {
                throw new BadRequestException("Deletion denied! You cannot delete a loan that you did not initiate.");
            }
        }

        // Soft delete all summaries
        for (BulkLoanSummaryModel summary : summaries) {
            summary.setIsDeleted(true);
            summary.setDeletedDate(now);
            summary.setDeletedBy(deletedByName);
            summary.setDeletedById(userProfile.getId());
            summary.setDeletedDate(getCurrentTimestamp());
            summary.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            summary.setLastModifiedById(userProfile.getId());
            summary.setLastModifiedDate(getCurrentTimestamp());
        }

        bulkLoanSummaryRepository.saveAll(summaries);

        // Also soft delete all associated bulk loan requests
        for (String batchId : batchIds) {
            List<BulkLoanRequestModel> requests = bulkLoanRequestRepository.findByBatchId(batchId);
            if (!requests.isEmpty()) {
                for (BulkLoanRequestModel request : requests) {
                    request.setIsDeleted(true);
                    request.setDeletedDate(now);
                    request.setDeletedById(userProfile.getId());
                    request.setDeleteBy(deletedByName);
                }
                bulkLoanRequestRepository.saveAll(requests);
                log.info("Soft deleted {} bulk loan request(s) associated with batch ID: {}", requests.size(), batchId);
            }
        }

        log.info("Successfully soft deleted {} bulk loan summar(ies) by user: {}", summaries.size(), deletedByName);

        return summaries.size();
    }

    /**
     * Get statistics for bulk upload summaries.
     *
     * @param loanType Optional loan type filter (INDIVIDUAL or CORPORATE)
     * @return BulkUploadStatsResponse containing statistics for all batches
     */
    public BulkUploadStatsResponse getBulkUploadStats(LoanTypesEnum loanType) {
        return getBulkUploadStats(loanType, false);
    }

    /**
     * Get statistics for bulk upload summaries.
     *
     * @param loanType Optional loan type filter (INDIVIDUAL or CORPORATE)
     * @param isDeleted Optional deleted filter
     * @return BulkUploadStatsResponse containing statistics for all batches
     */
    public BulkUploadStatsResponse getBulkUploadStats(LoanTypesEnum loanType, boolean isDeleted) {
        log.info("Retrieving bulk upload statistics for loanType: {}, isDeleted: {}", loanType, isDeleted);

        long totalBatches;
        long approvedBatches;
        long pendingApprovalBatches;
        long rejectedBatches;
        long failedBatches;
        long validatedBatches;
        long validatingBatches;

        if (loanType != null) {
            String loanTypeStr = loanType.name();

            totalBatches = bulkLoanSummaryRepository.countByLoanTypeAndIsDeleted(loanTypeStr, isDeleted);
            approvedBatches = bulkLoanSummaryRepository.countByStatusAndLoanTypeAndIsDeleted(BulkUploadStatus.APPROVED.name(), loanTypeStr, isDeleted);
            pendingApprovalBatches = bulkLoanSummaryRepository.countByStatusAndLoanTypeAndIsDeleted(BulkUploadStatus.PENDING_APPROVAL.name(), loanTypeStr, isDeleted);
            rejectedBatches = bulkLoanSummaryRepository.countByStatusAndLoanTypeAndIsDeleted(BulkUploadStatus.REJECTED.name(), loanTypeStr, isDeleted);
            failedBatches = bulkLoanSummaryRepository.countByStatusAndLoanTypeAndIsDeleted(BulkUploadStatus.FAILED.name(), loanTypeStr, isDeleted);
            validatedBatches = bulkLoanSummaryRepository.countByStatusAndLoanTypeAndIsDeleted(BulkUploadStatus.VALIDATED.name(), loanTypeStr, isDeleted);
            validatingBatches = bulkLoanSummaryRepository.countByStatusAndLoanTypeAndIsDeleted(BulkUploadStatus.VALIDATING.name(), loanTypeStr, isDeleted);
        } else {
            totalBatches = bulkLoanSummaryRepository.countByIsDeleted(isDeleted);
            approvedBatches = bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.APPROVED.name(), isDeleted);
            pendingApprovalBatches = bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.PENDING_APPROVAL.name(), isDeleted);
            rejectedBatches = bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.REJECTED.name(), isDeleted);
            failedBatches = bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.FAILED.name(), isDeleted);
            validatedBatches = bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.VALIDATED.name(), isDeleted);
            validatingBatches = bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.VALIDATING.name(), isDeleted);
        }

        BulkUploadStatsResponse stats = BulkUploadStatsResponse.builder()
                .totalBatches(totalBatches)
                .approvedBatches(approvedBatches)
                .pendingApprovalBatches(pendingApprovalBatches)
                .rejectedBatches(rejectedBatches)
                .failedBatches(failedBatches)
                .validatedBatches(validatedBatches)
                .validatingBatches(validatingBatches)
                .build();

        log.info("Bulk upload statistics for loanType {}, isDeleted {}: {} total batches, {} approved, {} pending approval, {} rejected",
                loanType, isDeleted, totalBatches, approvedBatches, pendingApprovalBatches, rejectedBatches);

        return stats;
    }

    /**
     * Processes bulk loan requests that are in APPROVED status and updates them to their final completion status.
     * <p>
     * This method is called by the scheduled cron job to ensure that loans stuck in APPROVED status
     * are properly completed. It finds all bulk loan requests with APPROVED status and updates them
     * to SUCCESSFUL status if they have been successfully disbursed.
     * </p>
     *
     * @return The number of bulk loan requests processed
     */
    public int processApprovedBulkLoans() {
        log.info("Starting to process approved bulk loans");

        try {
            // Find all bulk loan requests with APPROVED status
            List<BulkLoanRequestModel> approvedLoans = bulkLoanRequestRepository
                    .findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED);

            if (approvedLoans.isEmpty()) {
                log.info("No approved bulk loans found to process");
                return 0;
            }

            log.info("Found {} bulk loan requests with APPROVED status", approvedLoans.size());

            int processedCount = 0;
            int failedCount = 0;

            for (BulkLoanRequestModel bulkLoanRequest : approvedLoans) {
                try {
                    // Check if the loan has been disbursed (has a loan ID and loan account)
                    if (bulkLoanRequest.getLoanId() != null &&
                            bulkLoanRequest.getLoanAccount() != null &&
                            !bulkLoanRequest.getLoanAccount().isEmpty()) {

                        // Update status to SUCCESSFUL to indicate complete processing
                        bulkLoanRequest.setStatus(LoanStatus.SUCCESSFUL);
                        bulkLoanRequestRepository.save(bulkLoanRequest);

                        processedCount++;
                        log.info("Successfully updated bulk loan request {} to SUCCESSFUL status. Loan ID: {}, Loan Account: {}",
                                bulkLoanRequest.getRequestId(),
                                bulkLoanRequest.getLoanId(),
                                bulkLoanRequest.getLoanAccount());
                    } else {
                        // Loan is marked as APPROVED but hasn't been fully processed
                        log.warn("Bulk loan request {} is APPROVED but missing loan details. Loan ID: {}, Loan Account: {}",
                                bulkLoanRequest.getRequestId(),
                                bulkLoanRequest.getLoanId(),
                                bulkLoanRequest.getLoanAccount());
                    }
                } catch (Exception e) {
                    failedCount++;
                    log.error("Failed to process approved bulk loan request {}: {}",
                            bulkLoanRequest.getRequestId(), e.getMessage(), e);
                }
            }

            log.info("Completed processing approved bulk loans. Processed: {}, Failed: {}, Total: {}",
                    processedCount, failedCount, approvedLoans.size());

            return processedCount;

        } catch (Exception e) {
            log.error("Error processing approved bulk loans: {}", e.getMessage(), e);
            throw new RuntimeException("Error processing approved bulk loans: " + e.getMessage(), e);
        }
    }
}
