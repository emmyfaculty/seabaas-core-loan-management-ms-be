package co.peerless.seabaas.services;


import co.peerless.seabaas.client.account.opening.AccountOpeningClient;
import co.peerless.seabaas.client.account.opening.AccountOpeningRequestDto;
import co.peerless.seabaas.client.account.opening.AccountOpeningResponseDto;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.customer.management.CustomerProfileResponseDto;
import co.peerless.seabaas.client.customer.management.CustomerProfileRetrieverService;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.dto.AccountingEntryDto;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.LoanRepaymentScheduleDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.mapper.LoanUploadMapper;
import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanUploadStatus;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.LoanRestructuringException;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanUploadRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoanUploadUtil;
import co.peerless.seabaas.util.LoggerUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static co.peerless.seabaas.services.LoanService.ACTIVE;
import static co.peerless.seabaas.services.LoanService.APPROVED;
import static co.peerless.seabaas.services.LoanService.configuredObjectMapper;
import static co.peerless.seabaas.util.CommonUtil.extractBranchCode;
import static co.peerless.seabaas.util.CommonUtil.generateUniqueLoanAccountNumber;
import static co.peerless.seabaas.util.CommonUtil.getCurrentUserProfile;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;


@Service
public class LoanUploadService {

    @Autowired
    private LoggerUtil log;

    private final LoanUploadMapper loanUploadMapper;
    private final LoanUploadRepository repository;
    private final LoanRequestRepository loanRequestRepository;
    private final CamsService camsService;
    private final CustomerProfileRetrieverService customerProfileRetrieverService;
    private final RetrieveProductCreditFactoryDetails retrieveProductDetails;
    private final CommonUtil commonUtil;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    LocalDateTime startTime = LocalDateTime.now();
    ObjectMapper mapper = configuredObjectMapper();
    private final LoanActivityRepository loanActivityRepository;
    private final PropConfigs propConfigs;
    private final AccountOpeningClient accountOpeningClient;
    private final LoanRepository loanRepository;
    private final ModelMapper modelMapper;

    private final LoanRepaymentScheduleServiceV1 loanRepaymentScheduleService;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final AccountRetrieverClient accountRetrieverClient;

    public LoanUploadService(LoanUploadMapper loanUploadMapper, LoanUploadRepository repository,
                             LoanRequestRepository loanRequestRepository,
                             CamsService camsService,
                             CustomerProfileRetrieverService customerProfileRetrieverService,
                             RetrieveProductCreditFactoryDetails retrieveProductDetails,
                             CommonUtil commonUtil, SystemsAuditUtil systemsAuditUtil,
                             AuditLogPublisherService auditLogPublisherService,
                             LoanActivityRepository loanActivityRepository,
                             PropConfigs propConfigs,
                             AccountOpeningClient accountOpeningClient, LoanRepository loanRepository, ModelMapper modelMapper,
                             LoanRepaymentScheduleServiceV1 loanRepaymentScheduleService,
                             RetrieveProductCreditFactoryDetails productDetails,
                             LoanDisbursementService loanDisbursementService,
                             LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                             AccountRetrieverClient accountRetrieverClient) {
        this.loanUploadMapper = loanUploadMapper;
        this.repository = repository;
        this.loanRequestRepository = loanRequestRepository;
        this.camsService = camsService;
        this.customerProfileRetrieverService = customerProfileRetrieverService;
        this.retrieveProductDetails = retrieveProductDetails;
        this.commonUtil = commonUtil;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.loanActivityRepository = loanActivityRepository;
        this.propConfigs = propConfigs;
        this.modelMapper = modelMapper;
        this.productDetails = productDetails;
        this.accountOpeningClient = accountOpeningClient;
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
        this.loanDisbursementService = loanDisbursementService;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.accountRetrieverClient = accountRetrieverClient;
    }

    public List<LoanUploadModel> processFileAsync(MultipartFile file) {
        validateRequest(file);
        File tempFile = createTempFile(file);
        List<LoanUploadModel> loanRequests = parseExcel(tempFile);
        log.info("loan update sRequest {}", loanRequests);
        if (!loanRequests.isEmpty()) {
            loanRequests = repository.saveAll(loanRequests);
        } else {
            log.info("No valid loan  upload requests found to save.");
            throw new BadRequestException("No valid loan upload requests found to process.");
        }
        return loanRequests;
    }


    @Async
    public void processLoanRequests(List<LoanUploadModel> loanRequests) {
        String token = CommonUtil.getCurrentUserToken();
        List<String> errors = new ArrayList<>();
        UserProfileDto userProfile = getCurrentUserProfile();
        EocDateChangeResponse.Value businessData = camsService.eocDate();
        if (businessData == null || businessData.getDate() == null) {
            throw new BadRequestException("Error retrieving business date");
        }
        for (LoanUploadModel uploadModel : loanRequests) {
            try {
                log.info("Processing loan request: Customer {} ID = {}, Account No = {}", uploadModel.getId(), uploadModel.getCustomerId(), uploadModel.getAcctNo());
                LoanRequestModel loanRequestModel = new LoanRequestModel();
                loanUploadMapper.setLoanRequestDetails(loanRequestModel, uploadModel, businessData);
                loanUploadMapper.setLoanUserDetails(loanRequestModel, userProfile);
                CustomerProfileResponseDto.CustomerProfileDto customerProfileResponseDto = validateCustomerKYCProfile(String.valueOf(uploadModel.getCustomerId()), errors);
                if (customerProfileResponseDto != null) {
                    loanUploadMapper.setLoanCustomerDetails(loanRequestModel, customerProfileResponseDto);
                    AccountRetrieverResponseDto.AccountValue accountResponse = loanUploadMapper.getAccountDetails(uploadModel.getAcctNo(),
                            accountRetrieverClient, token, errors);
                    if (accountResponse != null) {
                        loanUploadMapper.seAccountDetails(loanRequestModel, uploadModel, accountResponse, customerProfileResponseDto, errors);
                    }
                }
                ProductResponseDto product = validateRequestAndFetchProductDetails(uploadModel.getProductId(), errors);
                if (product != null) {
                    loanUploadMapper.setLoanProductDetails(loanRequestModel, product);
                }
                if (!errors.isEmpty()) {
                    log.error("Errors found for Customer ID {}: {}", uploadModel.getCustomerId(), String.join("; ", errors));
                    uploadModel.setFailureReason(String.join("; ", errors));
                    uploadModel.setValidationStatus(LoanUploadStatus.FAILED.name());
                    uploadModel.setUpdatedDate(Timestamp.valueOf(LocalDateTime.now()));
                    uploadModel = repository.save(uploadModel);
                } else {
                    List<String> errors1 = new ArrayList<>();
                    uploadModel.setValidationStatus(LoanUploadStatus.SUCCESS.name());
                    uploadModel = repository.save(uploadModel);
                    Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
                    int daysInYear = (int) computeDays.get("year");
                    String interestComputeType = (String) computeDays.get("computeType");
                    Integer tenor = getTenor(loanRequestModel, uploadModel, interestComputeType, daysInYear);
                    loanRequestModel.setTenorValue(tenor);
                    loanRequestModel = loanRequestRepository.save(loanRequestModel);
                    log.info("Saved loan request for Customer ID {}: Loan Request ID = {}", uploadModel.getCustomerId(), loanRequestModel.getRequestId());
                    commonUtil.logLoanActivities(loanRequestModel.getRequestId(), "INITIATED", "Loan Upload booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);
                    try {
                        processApproval(loanRequestModel, errors1, product, uploadModel);
                    } catch (Exception ex) {
                        errors.add("error processing loan approval: " + ex.getMessage());
                        log.error("Error processing approval for Customer ID {}: {}", uploadModel.getCustomerId(), ex.getMessage());
                        uploadModel.setFailureReason(String.join("; ", errors));
                        uploadModel.setValidationStatus(LoanUploadStatus.FAILED.name());
                        repository.save(uploadModel);
                        continue;
                    }
                    log.info("Loan request processed successfully for Customer ID {}: Loan ID = {}", uploadModel.getCustomerId(), loanRequestModel.getRequestId());
                }
            } catch (Exception exception) {
                log.error("Unexpected error processing loan request for Customer ID {}: {}", uploadModel.getCustomerId(), exception.getMessage());
                uploadModel.setFailureReason("Unexpected error: " + exception.getMessage());
                uploadModel.setValidationStatus(LoanUploadStatus.FAILED.name());
                repository.save(uploadModel);
            }
        }
    }


    private int getTenor(LoanRequestModel loanRequestModel, LoanUploadModel loanUploadModel, String interestComputeType, Integer daysInYear) {
        int tenor = 0;
        LoanModel loanDto = modelMapper.map(loanRequestModel, LoanModel.class);
        if ("CUSTOM".equals(loanRequestModel.getRepaymentFrequency().name())) {
            tenor = loanRepaymentScheduleService.calculateCustomRepaymentPeriods(
                    loanRequestModel.getTenorPeriod(),
                    1,
                    loanRequestModel.getCustomTenorDuration(),
                    loanRequestModel.getBookingDate(),
                    loanRequestModel.getRepaymentStartDate(),
                    loanUploadModel.getEndDate(),
                    interestComputeType
            );
        } else {
            tenor = loanRepaymentScheduleService.calculateTotalRepaymentPeriods(
                    loanDto,
                    loanRequestModel.getInterestValueScheduledDate().toLocalDateTime().toLocalDate(),
                    loanUploadModel.getEndDate(),
                    daysInYear,
                    interestComputeType);
        }

        return tenor;
    }


    private void processApproval(LoanRequestModel loanRequestModel, List<String> errors, ProductResponseDto product, LoanUploadModel uploadModel) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        auditMetaInfoDto.setCustomerName(loanRequestModel.getCustomerName());
        auditMetaInfoDto.setAccountNumber(loanRequestModel.getAcctNo());
        auditMetaInfoDto.setLoanAmount(loanRequestModel.getPrincipal().toString());
        auditMetaInfoDto.setLoanProductName(loanRequestModel.getProductName());
        LoanRequestModel updatedLoanRequest = changeLoanObjectStatusToApproved(LoanActivityState.APPROVED, APPROVED, userProfile, loanRequestModel, token, propConfigs, errors);
        LoanModel loanModel = createLoanRecordWithoutDisbursement(updatedLoanRequest);
        updatedLoanRequest.setLoanId(loanModel.getLoanId());
        updatedLoanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
        updatedLoanRequest.setLoanMaturityDate(loanModel.getLoanMaturityDate());
        loanRequestRepository.save(updatedLoanRequest);
        Integer  repaymentCount = 0;
        if(uploadModel.getPaidRepaymentCount() != null && uploadModel.getPaidRepaymentCount() > 0){
            repaymentCount = uploadModel.getPaidRepaymentCount();
        }
        List<LoanRepaymentScheduleModel> loanRepaymentScheduleDtos = generateRepaymentSchedule(updatedLoanRequest.getRequestId(), loanModel, repaymentCount, uploadModel.getEndDate());
        Collection<LoanRepaymentScheduleModel> loanRepaymentScheduleCollection = new ArrayList<>(loanRepaymentScheduleDtos);
        LocalDate dueDate = loanDisbursementService.getLongestDueDateForLoanId(loanRepaymentScheduleCollection, updatedLoanRequest.getLoanId());
        loanModel.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));
        loanModel = loanRepository.save(loanModel);
//        processLoanAccountPayments(loanModel, loanRequestModel, loanRequestModel.getLoanAccount(), auditMetaInfoDto, product);
        log.info("successfully processed loan account payments for Loan ID = {}", updatedLoanRequest.getLoanId());
        commonUtil.logLoanActivities(loanRequestModel.getRequestId(), "APPROVED",
                "Loan migration " + updatedLoanRequest.getLoanRequestType().toString() + " reviewed by " + userProfile.getFirstname(),
                userProfile, "PERFORMING", loanActivityRepository);
        try {
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "",
                    startTime, "New  loan migration booking Booking", "", auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loanRequestModel.getLoanAccount(), loanRequestModel.getPrincipal().toString(),
                    loanRequestModel.getProductName(), loanRequestModel.getCustomerNumber(), loanRequestModel.getAcctNo(), httpServletRequest);
        } catch (JsonProcessingException e) {
            e.printStackTrace();
            log.error("Error while populating audit log: {}", e.getMessage());
        }
        commonUtil.logLoanActivities(loanRequestModel.getRequestId(), "INITIATED", " loan migration booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);

}


private void processLoanAccountPayments(LoanModel loanModel, LoanRequestModel newLoanRequest, String newLoanAccountNumber,
                                        AuditMetaInfoDto auditMetaInfoDto, ProductResponseDto product) {
    BigDecimal totalPenalty = BigDecimal.ZERO;
    BigDecimal totalInterestAccrued = BigDecimal.ZERO;
    BigDecimal principalOwed = loanModel.getPrincipal();
    String extraErrorMessage;
    List<String> successfulJournalTransactionIds = new ArrayList<>();
    try {

        postPaymentJournal(totalPenalty, totalInterestAccrued, principalOwed, loanModel, newLoanRequest, product,
                newLoanAccountNumber, auditMetaInfoDto, successfulJournalTransactionIds);

    } catch (Exception ex) {

        log.error("LoanUploadService | Error paying loan principal for loan ID ["
                + loanModel.getLoanId() + "]", ex);
        extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
        throw new LoanRestructuringException(
                String.format("Oops! We encountered an error while paying loan principal  this loan ID - %s %s", loanModel.getLoanId(), extraErrorMessage),
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

}

private void postPaymentJournal(BigDecimal totalPenalty, BigDecimal interestAccrued, BigDecimal principalOwed, LoanModel oldLoan, LoanRequestModel newLoanRequest, ProductResponseDto productResponseDto,
                                String newLoanAccountNumber, AuditMetaInfoDto auditMetaInfoDto, List<String> successfulJournalTransactionIds) {

    try {
        JournalResponseStatus journalResponseStatus;
        TransactionJournalDto transactionJournalDto = buildCustomerJournalDto(totalPenalty, interestAccrued, principalOwed,
                newLoanAccountNumber, oldLoan, newLoanRequest, auditMetaInfoDto, productResponseDto);
        log.info("LoanUploadService | Processing loan restructuring outstanding payments for Approver branch [{}]",
                oldLoan.getReviewerBranch());
        journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
        if (journalResponseStatus != null && journalResponseStatus.is_posting_success()) {
            successfulJournalTransactionIds.add(journalResponseStatus.getTransactionId());
        }
        log.info("LoanUploadService | processed loan restructuring journal posting successfully | {}", journalResponseStatus == null ? "" : journalResponseStatus.getJournal_response_body());
    } catch (Exception e) {
        log.error("LoanUploadService | Error processing loan restructuring journal posting", e);
        throw e;
    }
}


private TransactionJournalDto buildCustomerJournalDto(BigDecimal totalPenalty, BigDecimal interestAccrued, BigDecimal principalOwed, String newLoanAccountNumber,
                                                      LoanModel oldLoan, LoanRequestModel newLoanRequest, AuditMetaInfoDto auditMetaInfoDto,
                                                      ProductResponseDto productResponseDto) {

    List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
    BigDecimal totalDebitAmount = BigDecimal.ZERO;
    if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
        totalDebitAmount = totalDebitAmount.add(totalPenalty);
        Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                productResponseDto.getResponseData().getAccountingEntries(),
                AccountEventEnum.PenaltyRepayment);
        AccountingEntryDto accountingEntry = accountingEntryOptional.get();
        accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
            if (ledger.getType().equalsIgnoreCase("Credit")) {
                TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                        .creditAccountNumber(ledger.getAccountNumber())
                        .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s", AccountEventEnum.PenaltyRepayment, oldLoan.getProductName(), oldLoan.getLoanAccount()))
                        .creditAmount(roundBigDecimalAmount(totalPenalty))
                        .build();

                creditEntries.add(creditEntry);
            }
        });

    }

    if (interestAccrued.compareTo(BigDecimal.ZERO) > 0) {

        totalDebitAmount = totalDebitAmount.add(interestAccrued);
        Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                productResponseDto.getResponseData().getAccountingEntries(),
                AccountEventEnum.InterestRepayment);

        AccountingEntryDto accountingEntry = accountingEntryOptional.get();
        accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
            if (ledger.getType().equalsIgnoreCase("Credit")) {
                TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                        .creditAccountNumber(ledger.getAccountNumber())
                        .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s", AccountEventEnum.InterestRepayment, oldLoan.getProductName(), oldLoan.getLoanAccount()))
                        .creditAmount(roundBigDecimalAmount(interestAccrued))
                        .build();

                creditEntries.add(creditEntry);
            }
        });

    }

    if (principalOwed.compareTo(BigDecimal.ZERO) > 0) {
        totalDebitAmount = totalDebitAmount.add(principalOwed);
        TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                .creditAccountNumber(oldLoan.getLoanAccount())
                .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s", AccountEventEnum.PrincipalRepayment, oldLoan.getProductName(), oldLoan.getLoanAccount()))
                .creditAmount(roundBigDecimalAmount(principalOwed))
                .build();
        creditEntries.add(creditEntry);
    }


    auditMetaInfoDto.setDebitAccountLedgers(newLoanAccountNumber);

    String commaSeparatedCreditAccounts = creditEntries.stream()
            .map(TransactionJournalDto.CreditEntries::getCreditAccountNumber)
            .collect(Collectors.joining(","));

    auditMetaInfoDto.setCreditAccountLedgers(commaSeparatedCreditAccounts);


    TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
            .debitAccountNumber(newLoanAccountNumber)
            .debitNarration(String.format("Loan Booking - Loan: %s - Loan Ref: %s", oldLoan.getProductName(), oldLoan.getLoanAccount()))
            .debitAmount(roundBigDecimalAmount(totalDebitAmount))
            .build();

    return TransactionJournalDto.builder()
            .requestId(UUID.randomUUID().toString())
            .initiatedBy(newLoanRequest.getCreatedBy())
            .approvedBy(newLoanRequest.getReviewedBy())
            .transactionCategory(TRANSACTION_CATEGORY)
            .loanContractId(oldLoan.getLoanId().toString())
            .transactionSource(TRANSACTION_SOURCE)
            .transactionSubSource(TRANSACTION_SUBSOURCE)
            .initiatedByBranchCode(newLoanRequest.getInitiatorBranch())
            .approvedByBranchCode(newLoanRequest.getReviewerBranch())
            .thirdPartySource(SYSTEM_NAME)
            .currencyCode(newLoanRequest.getCurrency())
            .approvedDate(getUTCDateTimeStamp())
            .initiatedDate(getUTCDateTimeStamp())
            .valueDate(getUTCDateTimeStamp())
            .creditEntries(creditEntries)
            .debitEntries(List.of(debitEntry))
            .build();
}


private LoanModel createLoanRecordWithoutDisbursement(LoanRequestModel loanRequest) {
    LoanModel loanModel = new LoanModel();
    BeanUtils.copyProperties(loanRequest, loanModel);
    loanModel.setStatus(LoanStatus.DISBURSED);
    loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
    loanModel.setApplicationStage(LoanActivityState.PERFORMING);
    loanModel.setIsLoanRecord(true);
    loanModel = loanRepository.save(loanModel);
    return loanModel;
}


    private List<LoanRepaymentScheduleModel> generateRepaymentSchedule(UUID loanId, LoanModel loanModel, Integer repaymentCount, LocalDate endDate) {
        List<LoanRepaymentScheduleDto> scheduleDtos =
                loanRepaymentScheduleService.generateLoanRepaymentScheduleUpload(loanModel, endDate);

        List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = new ArrayList<>();
        BigDecimal totalPrincipal = BigDecimal.ZERO;
        BigDecimal totalInterest = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalAccruedInterest = BigDecimal.ZERO;
        BigDecimal totalDeferredInterest = BigDecimal.ZERO;
        BigDecimal totalOutstandingPrincipal = BigDecimal.ZERO;
        BigDecimal totalOpeningPrincipal = BigDecimal.ZERO;
        Integer totalDaysInPeriod = 0;

        int count = 0;

        for (LoanRepaymentScheduleDto dto : scheduleDtos) {
            if (repaymentCount != null && repaymentCount > 0 && count < repaymentCount) {
                totalPrincipal = totalPrincipal.add(Optional.ofNullable(dto.getPrincipal()).orElse(BigDecimal.ZERO));
                totalInterest = totalInterest.add(Optional.ofNullable(dto.getInterest()).orElse(BigDecimal.ZERO));
                totalAmount = totalAmount.add(Optional.ofNullable(dto.getTotalAmount()).orElse(BigDecimal.ZERO));
                totalAccruedInterest = totalAccruedInterest.add(Optional.ofNullable(dto.getAccuredInterest()).orElse(BigDecimal.ZERO));
                totalDeferredInterest = totalDeferredInterest.add(Optional.ofNullable(dto.getDeferredInterest()).orElse(BigDecimal.ZERO));
                totalOutstandingPrincipal = totalOutstandingPrincipal.add(Optional.ofNullable(dto.getOutstandingPrincialBalance()).orElse(BigDecimal.ZERO));
                totalOpeningPrincipal = totalOpeningPrincipal.add(Optional.ofNullable(dto.getOpeningPrincialBalance()).orElse(BigDecimal.ZERO));
                totalDaysInPeriod += Optional.of(dto.getPeriodsInDay()).orElse(0);
                count++;
            } else {
                LoanRepaymentScheduleModel model = new LoanRepaymentScheduleModel();
                model.setGracePeriod(dto.getGracePeriod());
                model.setDueDate(dto.getDueDate());
                model.setScheduleStartDate(dto.getScheduleStartDate());
                model.setTotalAmount(dto.getTotalAmount());
                model.setPrincipal(dto.getPrincipal());
                model.setInterest(dto.getInterest());
                model.setPaymentStatus(dto.getPaymentStatus());
                model.setCreatedBy(dto.getCreatedBy());
                model.setCreatedById(dto.getCreatedById());
                model.setDateCreated(dto.getDateCreated());
                model.setLastModifiedBy(dto.getLastModifiedBy());
                model.setLastModifiedById(dto.getLastModifiedById());
                model.setLastModifiedDate(dto.getLastModifiedDate());
                model.setLoanId(dto.getLoanId());
                model.setCurrency(dto.getCurrency());
                model.setTenantId(dto.getTenantId());
                model.setOpeningPrincipalBalance(dto.getOpeningPrincialBalance());
                model.setOutstandingPrincipalBalance(dto.getOutstandingPrincialBalance());
                model.setInterestAccrued(dto.getAccuredInterest());
                model.setDeferredInterest(dto.getDeferredInterest());
                model.setPeriodsInDay(dto.getPeriodsInDay());
                loanRepaymentScheduleModels.add(model);
            }
        }

        if (repaymentCount != null && repaymentCount > 0) {
            LoanRepaymentScheduleDto firstDto = scheduleDtos.get(0);
            LoanRepaymentScheduleDto lastPaidDto = scheduleDtos.get(repaymentCount - 1);
            LoanRepaymentScheduleModel paidModel = new LoanRepaymentScheduleModel();
            paidModel.setGracePeriod(firstDto.getGracePeriod());
            paidModel.setScheduleStartDate(firstDto.getScheduleStartDate());
            paidModel.setDueDate(lastPaidDto.getDueDate());
            paidModel.setTotalAmount(totalAmount);
            paidModel.setPrincipal(lastPaidDto.getPrincipal());
            paidModel.setInterest(totalInterest);
            paidModel.setPaymentStatus(LoanRepaymentStatus.PAID);
            paidModel.setDateFullyPaid(LocalDate.from(LocalDateTime.now()));
            paidModel.setCreatedBy(firstDto.getCreatedBy());
            paidModel.setCreatedById(firstDto.getCreatedById());
            paidModel.setDateCreated(firstDto.getDateCreated());
            paidModel.setLastModifiedBy(firstDto.getLastModifiedBy());
            paidModel.setLastModifiedById(firstDto.getLastModifiedById());
            paidModel.setLastModifiedDate(firstDto.getLastModifiedDate());
            paidModel.setLoanId(firstDto.getLoanId());
            paidModel.setCurrency(firstDto.getCurrency());
            paidModel.setTenantId(firstDto.getTenantId());
            paidModel.setOpeningPrincipalBalance(totalOpeningPrincipal);
            paidModel.setOutstandingPrincipalBalance(lastPaidDto.getOutstandingPrincialBalance());
            paidModel.setInterestAccrued(totalAccruedInterest);
            paidModel.setDeferredInterest(totalDeferredInterest);
            paidModel.setPeriodsInDay(totalDaysInPeriod);
            loanRepaymentScheduleModels.add(0, paidModel);
        }
        loanRepaymentScheduleModels = loanRepaymentScheduleRepository.saveAll(loanRepaymentScheduleModels);
        return loanRepaymentScheduleModels;
    }


private LoanRequestModel changeLoanObjectStatusToApproved(LoanActivityState loanActivityState, String comment, UserProfileDto user, LoanRequestModel existingLoanRequest, String accessToken, PropConfigs propConfigs, List<String> errors) {
    mapper.registerModule(new JavaTimeModule());
    String branchCode = "HQ";
    if (user.getBranch_code() != null && !user.getBranch_code().isEmpty()) {
        branchCode = extractBranchCode(user.getBranch_code().get(0));
    }
    String userFullName = String.format("%s %s", user.getFirstname(), user.getLastname());
    existingLoanRequest.setLastModifiedBy(userFullName);
    existingLoanRequest.setLastModifiedById(user.getId());
    existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
    existingLoanRequest.setApplicationStage(loanActivityState);

    existingLoanRequest.setStatus(LoanStatus.APPROVED);
    existingLoanRequest.setReviewedBy(userFullName);
    existingLoanRequest.setReviewedById(user.getId());
    existingLoanRequest.setReviewedDate(getCurrentTimestamp());
    existingLoanRequest.setReviewerBranch(branchCode);
    existingLoanRequest.setReviewerComment(comment);

    String loanAccountNumber = generateUniqueLoanAccountNumber(existingLoanRequest, loanRequestRepository);

    existingLoanRequest.setLoanAccount(loanAccountNumber);
    AccountOpeningRequestDto accountOpeningRequestDto = commonUtil.formulateAccountOpeningRequest(existingLoanRequest, propConfigs);
    try {
        log.info("LoanUploadService | changeLoanObjectStatusToApproved | InternalAccountOpening | Request: {}", mapper.writeValueAsString(accountOpeningRequestDto));
        AccountOpeningResponseDto accountOpeningResponse = accountOpeningClient.openInternalAccount(accountOpeningRequestDto, accessToken).getBody();
        log.info("LoanUploadService | changeLoanObjectStatusToApproved | InternalAccountOpening | Response: {}", mapper.writeValueAsString(accountOpeningResponse));
    } catch (Exception exception) {
        log.error("LoanUploadService | changeLoanObjectStatusToApproved | InternalAccountOpening | Exception: {}", exception.getLocalizedMessage());
        errors.add("Error opening internal loan account: " + exception.getLocalizedMessage());
    }

    return existingLoanRequest;
}

private void validateAccount() {
}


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


private CustomerProfileResponseDto.CustomerProfileDto validateCustomerKYCProfile(String customerId, List<String> errors) {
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
            log.info("LoanUploadService | validateCustomerKYCProfile | Customer's KYC is Incomplete and Account Status is Inactive");
            errors.add("LoanUploadService's KYC is Incomplete and Account Status is Inactive");
        } else if (!customerProfileDto.getStatus().equalsIgnoreCase(ACTIVE)) {
            log.info("LoanUploadService | validateCustomerKYCProfile | Customer's Account Status is Inactive");
            errors.add("Customer's Account Status is Inactive");
        } else if (!customerProfileDto.getApprovalStatus().equalsIgnoreCase(APPROVED)) {
            log.info("LoanUploadService | validateCustomerKYCProfile | Customer's KYC is Incomplete");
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
        log.info("LoanUploadService | createTempFile | Temporary file created: {}", tempFile.getAbsolutePath());
        return tempFile;
    } catch (IOException e) {
        log.error("LoanUploadService | createTempFile | Error creating temporary file: {}", e.getMessage(), e);
        throw new RuntimeException("Failed to create temporary file", e);
    }

}

private List<LoanUploadModel> parseExcel(File tempFile) {
    List<LoanUploadModel> loanRequests = new ArrayList<>();
    try {
        try (FileInputStream fis = new FileInputStream(tempFile);
             Workbook workbook = new XSSFWorkbook(fis)) {
            Sheet sheet = workbook.getSheetAt(0);
            Map<String, Integer> headerMap = loanUploadMapper.createHeaderMap(sheet.getRow(0));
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
            "paid_repayment_count", "end_date",
            "tenor_period", "is_moratorium_req", "moratorium_value",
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
            loan.setCreatedDate(Timestamp.valueOf(LocalDateTime.now()));
            loanRequests.add(loan);
            log.debug("Added loan request for row {}: customerId={}, acctNo={}", i + 1, loan.getCustomerId(), loan.getAcctNo());
        } else {
            log.warn("Skipping invalid loan request at row {}: missing customerId or acctNo", i + 1);
        }
    }
}


private LoanUploadModel parseRow(Row row, Map<String, Integer> headerMap) {
    LoanUploadModel loan = new LoanUploadModel();
    loanUploadMapper.setCustomerDetails(loan, row, headerMap);
    loanUploadMapper.setLoanRequestDetails(loan, row, headerMap);
    loanUploadMapper.setMoratoriumDetails(loan, row, headerMap);
    loanUploadMapper.setDisbursementDetails(loan, row, headerMap);
    loanUploadMapper.setRepaymentDetails(loan, row, headerMap);
    loanUploadMapper.setProductDetails(loan, row, headerMap);
    loanUploadMapper.setDateDetails(loan, row, headerMap);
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
