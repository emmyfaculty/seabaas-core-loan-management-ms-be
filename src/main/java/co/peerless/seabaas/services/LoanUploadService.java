package co.peerless.seabaas.services;


import co.peerless.seabaas.client.customer.management.CustomerProfileResponseDto;
import co.peerless.seabaas.client.customer.management.CustomerProfileRetrieverService;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.mapper.LoanUploadMapper;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.enums.LoanUploadStatus;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.CustomerKYCException;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanUploadRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoanUploadUtil;
import co.peerless.seabaas.util.LoggerUtil;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static co.peerless.seabaas.services.LoanService.ACTIVE;
import static co.peerless.seabaas.services.LoanService.APPROVED;
import static co.peerless.seabaas.util.CommonUtil.getCurrentUserProfile;


@Service
public class LoanUploadService {

    @Autowired
    private LoggerUtil log;

    private final LoanUploadMapper mapper;
    private final LoanUploadRepository repository;
    private final LoanRequestRepository loanRequestRepository;
    private final CamsService camsService;
    private final CustomerProfileRetrieverService customerProfileRetrieverService;
    private final RetrieveProductCreditFactoryDetails retrieveProductDetails;


    public LoanUploadService(LoanUploadMapper mapper, LoanUploadRepository repository, LoanRequestRepository loanRequestRepository, CamsService camsService, CustomerProfileRetrieverService customerProfileRetrieverService, RetrieveProductCreditFactoryDetails retrieveProductDetails) {
        this.mapper = mapper;
        this.repository = repository;
        this.loanRequestRepository = loanRequestRepository;
        this.camsService = camsService;
        this.customerProfileRetrieverService = customerProfileRetrieverService;
        this.retrieveProductDetails = retrieveProductDetails;
    }

    //    @Async
//    @Transactional
    public void processFileAsync(MultipartFile file) {
        validateRequest(file);
        File tempFile = createTempFile(file);
        List<LoanUploadModel> loanRequests = parseExcel(tempFile);
        log.info("loanRequest1 {}", loanRequests);
        if(!loanRequests.isEmpty()) {
            loanRequests = repository.saveAllAndFlush(loanRequests);
            processLoanRequests(loanRequests);
        }else {
            log.info("No valid loan requests found to save.");
        }
    }


    private void processLoanRequests(List<LoanUploadModel> loanRequests ) {
        List<String> errors = new ArrayList<>();
        UserProfileDto userProfile = getCurrentUserProfile();
        LoanRequestModel loanRequestModel = new LoanRequestModel();
        for (LoanUploadModel uploadModel : loanRequests) {
            log.info("Processing loan request: Customer {} ID = {}, Account No = {}", uploadModel.getId(), uploadModel.getCustomerId(), uploadModel.getAcctNo());
            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error retrieving business date");
            }
            mapper.setLoanUserDetails(loanRequestModel, userProfile);
            mapper.setLoanDetails(loanRequestModel, uploadModel, businessData);
            mapper.seAccountDetails(loanRequestModel, uploadModel);
            CustomerProfileResponseDto.CustomerProfileDto customerProfileResponseDto =validateCustomerKYCProfile(String.valueOf(uploadModel.getCustomerId()), errors);
            if (customerProfileResponseDto != null) {
                mapper.setLoanCustomerDetails(loanRequestModel, customerProfileResponseDto);
            }
//            CustomerProfileResponseDto.CustomerProfileDto customerProfileResponseDto = validateAccount(String.valueOf(uploadModel.getCustomerId()), errors);
//            if (customerProfileResponseDto != null) {
//                mapper.seAccountDetails(loanRequestModel, customerProfileResponseDto);
//            }
            ProductResponseDto product = validateRequestAndFetchProductDetails(uploadModel.getProductId(), errors);
            if(product != null) {
                mapper.setLoanProductDetails(loanRequestModel, product);
            }
            if(!errors.isEmpty()) {
                log.error("Errors found for Customer ID {}: {}", uploadModel.getCustomerId(), String.join("; ", errors));
                uploadModel.setFailureReason(String.join("; ", errors));
                uploadModel.setValidationStatus(LoanUploadStatus.FAILED.name());
                repository.save(uploadModel);
            }else {
                uploadModel.setValidationStatus(LoanUploadStatus.SUCCESS.name());
                repository.save(uploadModel);
                loanRequestRepository.save(loanRequestModel);
            }
        }
    }


    private void validateAccount() {}


    private ProductResponseDto validateRequestAndFetchProductDetails(UUID productId, List<String> errors) {
        ProductResponseDto product = null;
            try {
                product = retrieveProductDetails.retrieveProductDetails(productId);
            } catch (Exception ex) {
                errors.add("unable to retrieve product details for product id " + productId);
                log.error("unable to retrieve product details" + ex.getMessage());
            }
        return product;
    }





    private CustomerProfileResponseDto.CustomerProfileDto validateCustomerKYCProfile(String customerId,  List<String> errors) {
            CustomerProfileResponseDto.CustomerProfileDto customerProfileDto = null;
            try {
                customerProfileDto = customerProfileRetrieverService
                        .retrieveCustomerProfile(customerId);
            } catch (Exception ex) {
                errors.add("unable to retrieve customer details for customer id " + customerId);
                log.error("unable to retrieve customer details" + ex.getMessage());
            }
            if (customerProfileDto != null) {
                if (!customerProfileDto.getStatus().equalsIgnoreCase(ACTIVE)
                        && !customerProfileDto.getApprovalStatus().equalsIgnoreCase(APPROVED)) {
                    log.info("LoanService | createLoan | Customer's KYC is Incomplete and Account Status is Inactive");
                    errors.add("Customer's KYC is Incomplete and Account Status is Inactive");
                } else if (!customerProfileDto.getStatus().equalsIgnoreCase(ACTIVE)) {
                    log.info("LoanService | createLoan | Customer's Account Status is Inactive");
                    errors.add("Customer's Account Status is Inactive");
                } else if (!customerProfileDto.getApprovalStatus().equalsIgnoreCase(APPROVED)) {
                    log.info("LoanService | createLoan | Customer's KYC is Incomplete");
                    errors.add("Customer's KYC is Incomplete");
                }
            }
          return customerProfileDto;
    }


    private File createTempFile(MultipartFile file) {
        try {
            String TEMP_PATH = "loan_upload_";
            File tempFile = Files.createTempFile(TEMP_PATH, ".xlsx").toFile();
            file.transferTo(tempFile);
            log.info("Temporary file created: {}", tempFile.getAbsolutePath());
            return tempFile;
        } catch (IOException e) {
            log.error("Error creating temporary file: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to create temporary file", e);
        }

    }

    private List<LoanUploadModel> parseExcel(File tempFile) {
        List<LoanUploadModel> loanRequests = new ArrayList<>();
        try {
            try (FileInputStream fis = new FileInputStream(tempFile);
                 Workbook workbook = new XSSFWorkbook(fis)) {
                Sheet sheet = workbook.getSheetAt(0);
                Map<String, Integer> headerMap = mapper.createHeaderMap(sheet.getRow(0));
                validateHeaderMap(headerMap);
                processRows(sheet, loanRequests, headerMap);
            }
        } catch (IOException e) {
            log.error("Error processing Excel file: {}", e.getMessage(), e);
        } finally {
            deleteTempFile(tempFile);
        }
        return loanRequests;
    }

    private void deleteTempFile(File tempFile) {
        if (tempFile != null && tempFile.exists()) {
            try {
                Files.deleteIfExists(tempFile.toPath());
                log.info("Temporary file deleted: {}", tempFile.getAbsolutePath());
            } catch (IOException e) {
                log.error("Failed to delete temporary file: {}", tempFile.getAbsolutePath(), e);
            }
        }
    }


    private void validateRequest(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File is empty, please populate your excel file");
        }
        String filename = Objects.requireNonNull(file.getOriginalFilename());
        if (!filename.endsWith(".xlsx") && !filename.endsWith(".xls")) {
            throw new IllegalArgumentException("Invalid file format. Please upload a .xlsx or .xls file");
        }
    }

    private void validateHeaderMap(Map<String, Integer> headerMap) throws IOException {
        String[] requiredHeaders = {
                "customer_id", "acct_no", "product_purpose", "principal", "interest_rate",
                "tenor_value", "tenor_period", "is_moratorium_req", "moratorium_value",
                "moratorium_period", "moratorium_duration", "disburse_method", "disburse_acct",
                "disburse_date", "is_disburse_not_req", "repayment_source", "repayment_acct",
                "equity_contribution", "repayment_frequency", "repayment_pattern",
                "disbursement_account_source", "interest_accrual_option", "product_id",
                "relationship_officer", "custom_tenor", "custom_tenor_duration",
                "interest_value_effective_date", "interest_value_scheduled_date",
                "bullet_type", "repayment_start_date", "booking_date"
        };
        for (String header : requiredHeaders) {
            if (!headerMap.containsKey(header)) {
                log.error("Missing required header: {}", header);
                throw new IOException("Missing required header: " + header);
            }
        }
    }


    private void processRows(Sheet sheet, List<LoanUploadModel> loanRequests, Map<String, Integer> headerMap) {
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null || isEmptyRow(row, headerMap)) {
                log.debug("Skipping empty or null row at index: {}", i);
                continue;
            }
            LoanUploadModel loan = parseRow(row, headerMap);
            if (isValidLoan(loan)) {
                loanRequests.add(loan);
                log.debug("Added loan request for row {}: customerId={}, acctNo={}", i + 1, loan.getCustomerId(), loan.getAcctNo());
            } else {
                log.warn("Skipping invalid loan request at row {}: missing customerId or acctNo", i + 1);
            }
        }
    }


    private LoanUploadModel parseRow(Row row, Map<String, Integer> headerMap) {
        LoanUploadModel loan = new LoanUploadModel();
        mapper.setCustomerDetails(loan, row, headerMap);
        mapper.setLoanDetails(loan, row, headerMap);
        mapper.setMoratoriumDetails(loan, row, headerMap);
        mapper.setDisbursementDetails(loan, row, headerMap);
        mapper.setRepaymentDetails(loan, row, headerMap);
        mapper.setProductDetails(loan, row, headerMap);
        mapper.setDateDetails(loan, row, headerMap);
        return loan;
    }


    private boolean isValidLoan(LoanUploadModel loan) {
        return loan.getCustomerId() != null &&
                loan.getAcctNo() != null && !loan.getAcctNo().trim().isEmpty();
    }

    private boolean isEmptyRow(Row row, Map<String, Integer> headerMap) {
        for (String header : headerMap.keySet()) {
            Cell cell = row.getCell(headerMap.get(header));
            String value = LoanUploadUtil.getCellValue(cell);
            if (value != null && !value.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
