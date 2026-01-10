package co.peerless.seabaas.services;

import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.enums.LoanUploadType;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.LoanUploadModel;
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

@Service
public class BulkLoanUploadService {

    @Autowired
    private LoggerUtil log;

    private final LoanUploadRepository repository;

    public BulkLoanUploadService(LoanUploadRepository repository) {
        this.repository = repository;
    }

    public List<LoanUploadModel> processBulkUploadFile(MultipartFile file, LoanTypesEnum loanType) {
        validateRequest(file);
        File tempFile = FileUtil.createTempFile(file, "bulk_loan_upload_", ".csv");
        List<LoanUploadModel> loanRequests = parseBulkUploadCsv(tempFile, loanType);
        log.info("Bulk loan upload requests: {}", loanRequests);
        if (loanRequests.isEmpty()) {
            log.info("No valid loan upload requests found to save.");
            throw new BadRequestException("No valid loan upload requests found to process.");
        }
        return repository.saveAll(loanRequests);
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
                    
                    LoanUploadModel loan = parseBulkUploadRow(values, headerMap, loanType);
                    if (isValidBulkUploadLoan(loan)) {
                        loan.setCreatedDate(Timestamp.valueOf(LocalDateTime.now()));
                        loanRequests.add(loan);
                        log.debug("Added bulk loan request for row {}: acctNo={}", rowIndex + 1, loan.getAcctNo());
                    } else {
                        log.warn("Skipping invalid loan request at row {}: missing required fields", rowIndex + 1);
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
                headerMap.put(headers[i].trim().toLowerCase(), i);
            }
        }
        return headerMap;
    }

    private void validateBulkUploadHeaders(Map<String, Integer> headerMap, String[] providedHeaders) {
        // Exact headers as expected (case-insensitive matching)
        String[] requiredHeaders = {
            "Account number", "Loan product", "Loan Purpose", "Principal amount ",
            "Interest rate ", "Loan tenor value", "Loan tenor period", "Repayment pattern", "Repayment frequency",
            "Disbursement account", "Repayment account"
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
                ". Provided headers: [" + providedHeadersStr + "]. Expected headers: Account number, Loan product, Loan Purpose, Principal amount, Interest rate, Loan tenor value, Loan tenor period, Repayment pattern, Repayment frequency, Disbursement account, Repayment account");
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
                "Invalid number of columns. Expected %d columns but found %d. Provided headers: [%s]. Please ensure the CSV has exactly these headers: Account number, Loan product, Loan Purpose, Principal amount, Interest rate, Loan tenor value, Loan tenor period, Repayment pattern, Repayment frequency, Disbursement account, Repayment account",
                expectedColumnCount, headerMap.size(), providedHeadersStr));
        }
    }

    private LoanUploadModel parseBulkUploadRow(String[] values, Map<String, Integer> headerMap, LoanTypesEnum loanType) {
        LoanUploadModel loan = new LoanUploadModel();
        
        // Account number -> acct_no (matches "Account number")
        String acctNo = getValueByHeader(values, headerMap, "Account number");
        loan.setAcctNo(acctNo);
        
        // Loan product -> product_id (will need to be resolved later, for now set as null)
        String loanProduct = getValueByHeader(values, headerMap, "Loan product");
        // Product ID lookup would be done later in processing
        
        // Loan Purpose -> product_purpose (matches "Loan Purpose")
        String loanPurpose = getValueByHeader(values, headerMap, "Loan Purpose");
        loan.setProductPurpose(loanPurpose);
        
        // Principal amount -> principal (matches "Principal amount " with trailing space)
        String principalStr = getValueByHeader(values, headerMap, "Principal amount ");
        loan.setPrincipal(LoanUploadUtil.parseDouble(principalStr));
        
        // Interest rate -> interest_rate (matches "Interest rate " with trailing space)
        String interestRateStr = getValueByHeader(values, headerMap, "Interest rate ");
        loan.setInterestRate(LoanUploadUtil.parseDouble(interestRateStr));
        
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
            // Normalize the period value (e.g., "Months" -> "MONTHS")
            String normalizedPeriod = loanTenorPeriod.trim().toUpperCase();
            // Handle common variations
            if (normalizedPeriod.contains("MONTH")) {
                loan.setTenorPeriod("MONTHS");
            } else if (normalizedPeriod.contains("YEAR")) {
                loan.setTenorPeriod("YEARS");
            } else if (normalizedPeriod.contains("WEEK")) {
                loan.setTenorPeriod("WEEKS");
            } else if (normalizedPeriod.contains("DAY")) {
                loan.setTenorPeriod("DAYS");
            } else {
                loan.setTenorPeriod(normalizedPeriod);
            }
        }
        
        // Repayment pattern -> repayment_pattern
        String repaymentPattern = getValueByHeader(values, headerMap, "Repayment pattern");
        loan.setRepaymentPattern(repaymentPattern);
        
        // Repayment frequency -> repayment_frequency
        String repaymentFrequency = getValueByHeader(values, headerMap, "Repayment frequency");
        loan.setRepaymentFrequency(repaymentFrequency);
        
        // Disbursement account -> disburse_acct
        String disburseAcct = getValueByHeader(values, headerMap, "Disbursement account");
        loan.setDisburseAcct(disburseAcct);
        
        // Repayment account -> repayment_acct
        String repaymentAcct = getValueByHeader(values, headerMap, "Repayment account");
        loan.setRepaymentAcct(repaymentAcct);
        
        // Set default values for bulk upload
        loan.setDisburseMethod("DIRECT_CREDIT");
        loan.setDisbursementAccountSource("CUSTOMER_ACCOUNT");
        loan.setRepaymentSource("CUSTOMER_ACCOUNT");
        loan.setIsDisburseNotReq(false);
        loan.setIsMoratoriumReq(false);
        loan.setEquityContribution(0);
        loan.setInterestAccrualOption("DAILY");
        loan.setBulletType("NONE");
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

    private boolean isValidBulkUploadLoan(LoanUploadModel loan) {
        return loan.getAcctNo() != null && !loan.getAcctNo().trim().isEmpty() &&
               loan.getPrincipal() != null && loan.getPrincipal() > 0 &&
               loan.getInterestRate() != null && loan.getInterestRate() > 0 &&
               loan.getTenorValue() != null && loan.getTenorValue() > 0;
    }
}


