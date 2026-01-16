package co.peerless.seabaas.services;

import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestAccrualOptionEnum;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.enums.LoanUploadType;
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.configs.BulkUploadProperties;
import co.peerless.seabaas.repository.lms.LoanUploadRepository;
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
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class BulkLoanUploadService {

    @Autowired
    private LoggerUtil log;

    private final LoanUploadRepository repository;
    private final BulkUploadProperties bulkUploadProperties;

    public BulkLoanUploadService(LoanUploadRepository repository,
                                 BulkUploadProperties bulkUploadProperties) {
        this.repository = repository;
        this.bulkUploadProperties = bulkUploadProperties;
    }

    public List<LoanUploadModel> processBulkUploadFile(MultipartFile file, LoanTypesEnum loanType) {
        validateRequest(file);
        File tempFile = FileUtil.createTempFile(file, "bulk_loan_upload_", ".csv");
        List<LoanUploadModel> loanRequests = parseBulkUploadCsv(tempFile, loanType);
        log.info("Bulk loan upload requests count: {}", loanRequests.size());
        if (loanRequests.isEmpty()) {
            log.info("No valid loan upload requests found to save.");
            throw new BadRequestException("No valid loan upload requests found to process.");
        }
        return batchSave(loanRequests);
    }

    private List<LoanUploadModel> batchSave(List<LoanUploadModel> loanRequests) {
        int batchSize = bulkUploadProperties.getBatchSize();
        List<LoanUploadModel> savedLoans = new ArrayList<>();
        for (int i = 0; i < loanRequests.size(); i += batchSize) {
            int endIndex = Math.min(i + batchSize, loanRequests.size());
            List<LoanUploadModel> batch = loanRequests.subList(i, endIndex);
            List<LoanUploadModel> savedBatch = repository.saveAll(batch);
            savedLoans.addAll(savedBatch);
            log.debug("Saved batch {} of {}", (i / batchSize) + 1, (loanRequests.size() + batchSize - 1) / batchSize);
        }
        log.info("Successfully saved {} loan upload records", savedLoans.size());
        return savedLoans;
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
            "Account number", "Customer id", "Loan product id", "Loan purpose", "Principal amount",
            "Interest rate", "Loan tenor value", "Loan tenor period", "Repayment pattern", "Repayment frequency",
            "Disbursement account", "Repayment account", "Relationship officer id", "Relationship officer name", "Relationship officer email"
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
                ". Provided headers: [" + providedHeadersStr + "]. Expected headers: Account number, Customer id, Loan product id, Loan purpose, Principal amount, Interest rate, Loan tenor value, Loan tenor period, Repayment pattern, Repayment frequency, Disbursement account, Repayment account, Relationship officer id, Relationship officer name, Relationship officer email");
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

        // Customer id -> customer_id
        String customerIdStr = getValueByHeader(values, headerMap, "Customer id");
        loan.setCustomerId(LoanUploadUtil.parseUUID(customerIdStr));

        // Loan product -> product_id (will need to be resolved later, for now set as null)
        String loanProduct = getValueByHeader(values, headerMap, "Loan product id");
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
            errors.add("Loan product id is required and must be a valid UUID");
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
}


