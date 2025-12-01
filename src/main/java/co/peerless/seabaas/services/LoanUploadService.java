package co.peerless.seabaas.services;


import co.peerless.seabaas.client.account.opening.AccountOpeningClient;
import co.peerless.seabaas.client.account.opening.AccountOpeningRequestDto;
import co.peerless.seabaas.client.account.opening.AccountOpeningResponseDto;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.customer.enquiries.CustomerEnquiriesProfileResponseDto;
import co.peerless.seabaas.client.customer.enquiries.CustomerEnquiriesProfileRetrieverService;
import co.peerless.seabaas.client.journal.TransactionJournalCreatorClient;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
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
import co.peerless.seabaas.enums.BatchPostStatus;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.LoanUploadStatus;
import co.peerless.seabaas.enums.PostItem;
import co.peerless.seabaas.enums.PostProcess;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.enums.WebHookStatus;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.LoanRestructuringException;
import co.peerless.seabaas.exceptions.UnProcessableEntityException;
import co.peerless.seabaas.model.lms.JournalPostRepayModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.repository.lms.JournalRepaymentPostRepository;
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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static co.peerless.seabaas.services.LoanService.ACTIVE;
import static co.peerless.seabaas.services.LoanService.APPROVED;
import static co.peerless.seabaas.services.LoanService.configuredObjectMapper;
import static co.peerless.seabaas.util.CommonUtil.extractBranchCode;
import static co.peerless.seabaas.util.CommonUtil.generateUniqueLoanAccountNumber;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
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
    private final CustomerEnquiriesProfileRetrieverService customerEnquiriesProfileRetrieverService;
    private final RetrieveProductCreditFactoryDetails retrieveProductDetails;
    private final CommonUtil commonUtil;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    ObjectMapper mapper = configuredObjectMapper();
    private final LoanActivityRepository loanActivityRepository;
    private final PropConfigs propConfigs;
    private final AccountOpeningClient accountOpeningClient;
    private final LoanRepository loanRepository;
    private final LoanUploadRepaymentScheduleService uploadRepaymentScheduleService;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final AccountRetrieverClient accountRetrieverClient;
    private final JournalRepaymentPostRepository journalPostingRepository;
    private final SystemUserAuthenticationService systemUserAuthenticationService;
    private final TransactionJournalCreatorClient transactionJournalCreatorClient;
    private final RetrieveUserDetailsService retrieveUserDetailsService;


    private String accessToken;
    private  UserProfileDto userProfile ;

    public LoanUploadService(LoanUploadMapper loanUploadMapper, LoanUploadRepository repository,
                             LoanRequestRepository loanRequestRepository,
                             CamsService camsService,
                             CustomerEnquiriesProfileRetrieverService customerEnquiriesProfileRetrieverService,
                             RetrieveProductCreditFactoryDetails retrieveProductDetails,
                             CommonUtil commonUtil, SystemsAuditUtil systemsAuditUtil,
                             AuditLogPublisherService auditLogPublisherService,
                             LoanActivityRepository loanActivityRepository,
                             PropConfigs propConfigs,
                             AccountOpeningClient accountOpeningClient, LoanRepository loanRepository,
                             LoanUploadRepaymentScheduleService uploadRepaymentScheduleService,
                             LoanDisbursementService loanDisbursementService,
                             LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                             AccountRetrieverClient accountRetrieverClient, JournalRepaymentPostRepository journalPostingRepository, SystemUserAuthenticationService systemUserAuthenticationService, TransactionJournalCreatorClient transactionJournalCreatorClient, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.loanUploadMapper = loanUploadMapper;
        this.repository = repository;
        this.loanRequestRepository = loanRequestRepository;
        this.camsService = camsService;
        this.customerEnquiriesProfileRetrieverService = customerEnquiriesProfileRetrieverService;
        this.retrieveProductDetails = retrieveProductDetails;
        this.commonUtil = commonUtil;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.loanActivityRepository = loanActivityRepository;
        this.propConfigs = propConfigs;
        this.uploadRepaymentScheduleService = uploadRepaymentScheduleService;
        this.accountOpeningClient = accountOpeningClient;
        this.loanRepository = loanRepository;
        this.loanDisbursementService = loanDisbursementService;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.accountRetrieverClient = accountRetrieverClient;
        this.journalPostingRepository = journalPostingRepository;
        this.systemUserAuthenticationService = systemUserAuthenticationService;
        this.transactionJournalCreatorClient = transactionJournalCreatorClient;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    public List<LoanUploadModel> processFileAsync(MultipartFile file) {
        validateRequest(file);
        File tempFile = createTempFile(file);
        List<LoanUploadModel> loanRequests = parseExcel(tempFile);
        log.info("Loan upload requests: {}", loanRequests);

        if (loanRequests.isEmpty()) {
            log.info("No valid loan upload requests found to save.");
            throw new BadRequestException("No valid loan upload requests found to process.");
        }
        return repository.saveAll(loanRequests);
    }

    @Async
    public void processLoanRequests(List<LoanUploadModel> loanRequests) {
        try {
            this.accessToken = systemUserAuthenticationService.getSystemUserToken();
            log.info("Retrieved system user access token for loan processing");


            DecodeDto decodeDto = new DecodeDto();
            decodeDto.setToken(this.accessToken);
            this.userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto, this.accessToken);
            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error retrieving business date");
            }
            for (LoanUploadModel uploadModel : loanRequests) {
                try {
                    List<String> errors = new ArrayList<>();
                    log.info("Processing loan request: Customer {} ID = {}, Account No = {}", uploadModel.getId(), uploadModel.getCustomerId(), uploadModel.getAcctNo());
                    LoanRequestModel loanRequestModel = new LoanRequestModel();
                    loanUploadMapper.setLoanRequestDetails(loanRequestModel, uploadModel, businessData);
                    loanUploadMapper.setLoanUserDetails(loanRequestModel, userProfile);
                    CustomerEnquiriesProfileResponseDto.CustomerProfileDto customerProfileResponseDto = validateCustomerKYCProfile(String.valueOf(uploadModel.getCustomerId()), errors);
                    if (customerProfileResponseDto != null) {
                        loanUploadMapper.setLoanCustomerDetails(loanRequestModel, customerProfileResponseDto);
                        AccountRetrieverResponseDto.AccountValue accountResponse = getAccountDetails(uploadModel.getAcctNo(),
                                accountRetrieverClient, errors);
                        if (accountResponse != null) {
                            loanUploadMapper.seAccountDetails(loanRequestModel, uploadModel, accountResponse, customerProfileResponseDto, errors);
                        }
                    }
                    ProductResponseDto product = validateRequestAndFetchProductDetails(uploadModel.getProductId(), errors);
                    BigDecimal interest = BigDecimal.valueOf(uploadModel.getInterestRate());
                    if (product != null && product.getResponseData() != null) {
                        validateInterestRate(interest, product, uploadModel.getProductId(), errors);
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
                        Integer tenor = getTenor(uploadModel);
                        loanRequestModel.setTenorValue(tenor);
                        loanRequestModel.setTenorPeriod(LoanTenorPeriod.DAYS);
                        loanRequestModel = loanRequestRepository.save(loanRequestModel);
                        log.info("Saved loan request for Customer ID {}: Loan Request ID = {}", uploadModel.getCustomerId(), loanRequestModel.getRequestId());
                        commonUtil.logLoanActivities(loanRequestModel.getRequestId(), "INITIATED", "Loan Upload booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);
                        try {
                            processApproval(loanRequestModel, errors1, product, uploadModel, businessData);
                        } catch (Exception ex) {
                            ex.printStackTrace();
                            errors.add("error processing loan approval: " + ex.getMessage());
                            log.error("Error processing approval for Customer ID {}: {}", uploadModel.getCustomerId(), ex.getMessage());
                            uploadModel.setFailureReason(String.join("; ", errors) + " " +  ex.getMessage());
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
                    continue;
                }
            }
        }catch (Exception exception) {
            exception.printStackTrace();
            log.info("processLoanRequests - Error processing loan requests: {}", exception.getMessage());
        }
    }




    public AccountRetrieverResponseDto.AccountValue getAccountDetails(String accountNo, AccountRetrieverClient accountRetrieverClient,
                                                                      List<String> errors ) {
        try {
            ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                    .fetchAccountDetails(accountNo, CommonUtil.prependBearerToAccessToken(this.accessToken));
            if(accountDetails.getStatusCode().is2xxSuccessful()){
                if(Objects.nonNull(accountDetails.getBody()) && accountDetails.getBody().getValue() != null){
                    return accountDetails.getBody().getValue();
                }
            }
        }catch (Exception exception){
            exception.printStackTrace();
            errors.add("Error retrieving account details for account number: " + accountNo + " - " + exception.getMessage());
        }
        return null;
    }

//    public LocalDate convertToWATDate( String bookingDate) {
//        try {
//            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
//            LocalDateTime localDateTime = LocalDateTime.parse(bookingDate, formatter);
//            return localDateTime.toLocalDate();
//        } catch (DateTimeParseException e) {
//            throw new BadRequestException("Invalid date format. Please use yyyy-MM-dd HH:mm:ss } " + e.getMessage() + " "  + bookingDate);
//        }
//    }


    public LocalDate convertToWATDate( String bookingDate) {
        try {
            return LocalDate.parse(bookingDate.split(" ")[0]);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Invalid date format. Please use yyyy-MM-dd HH:mm:ss } " + e.getMessage() + " "  + bookingDate);
        }
    }





    private int getTenor( LoanUploadModel loanUploadModel) {
        int days = (int) ChronoUnit.DAYS.between(convertToWATDate(loanUploadModel.getInterestValueScheduledDate()), loanUploadModel.getEndDate());
        return days;
    }

    private void processApproval(LoanRequestModel loanRequestModel, List<String> errors, ProductResponseDto product, LoanUploadModel uploadModel, EocDateChangeResponse.Value businessData) {
        try {
        LocalDateTime startTime = LocalDateTime.now();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        auditMetaInfoDto.setCustomerName(loanRequestModel.getCustomerName());
        auditMetaInfoDto.setAccountNumber(loanRequestModel.getAcctNo());
        auditMetaInfoDto.setLoanAmount(loanRequestModel.getPrincipal().toString());
        auditMetaInfoDto.setLoanProductName(loanRequestModel.getProductName());
        LoanRequestModel updatedLoanRequest = changeLoanObjectStatusToApproved(LoanActivityState.APPROVED, APPROVED, this.userProfile, loanRequestModel, propConfigs, errors);
        LoanModel loanModel = createLoanRecordWithoutDisbursement(updatedLoanRequest);
        updatedLoanRequest.setLoanId(loanModel.getLoanId());
        updatedLoanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
        updatedLoanRequest.setLoanMaturityDate(loanModel.getLoanMaturityDate());
        loanRequestRepository.save(updatedLoanRequest);
        Integer  repaymentCount = 0;
        if(uploadModel.getPaidRepaymentCount() != null && uploadModel.getPaidRepaymentCount() > 0){
            repaymentCount = uploadModel.getPaidRepaymentCount();
        }
        List<LoanRepaymentScheduleModel> loanRepaymentScheduleDtos = generateRepaymentSchedule(updatedLoanRequest.getRequestId(), loanModel, repaymentCount, uploadModel);
        Collection<LoanRepaymentScheduleModel> loanRepaymentScheduleCollection = new ArrayList<>(loanRepaymentScheduleDtos);
        LocalDate dueDate = loanDisbursementService.getLongestDueDateForLoanId(loanRepaymentScheduleCollection, updatedLoanRequest.getLoanId());
        loanModel.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));
        loanModel = loanRepository.save(loanModel);

        if(propConfigs.isPostMigratedLoans()) {
            processLoanDisbursement(loanModel, uploadModel, businessData, product);
            processPaymentRepayment(loanModel, uploadModel, product, loanRepaymentScheduleDtos, businessData);
        }
        log.info("successfully processed loan account payments for Loan ID = {}", updatedLoanRequest.getLoanId());
        commonUtil.logLoanActivities(loanRequestModel.getRequestId(), "APPROVED",
                "Loan migration " + updatedLoanRequest.getLoanRequestType().toString() + " reviewed by " + userProfile.getFirstname(),
                userProfile, "PERFORMING", loanActivityRepository);

            systemsAuditUtil.populateSuccessCallLoanUpload(this.userProfile, auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "",
                    startTime, "New  loan migration booking Booking", "", auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loanRequestModel.getLoanAccount(), loanRequestModel.getPrincipal().toString(),
                    loanRequestModel.getProductName(), loanRequestModel.getCustomerNumber(), loanRequestModel.getAcctNo(), httpServletRequest);
        }  catch (BadRequestException e) {
            throw  e;
        }
        catch (JsonProcessingException e) {
            e.printStackTrace();
            log.error("Error while populating audit log: {}", e.getMessage());
            throw new BadRequestException("Error processing loan approval: " + e.getMessage());
        }
        commonUtil.logLoanActivities(loanRequestModel.getRequestId(), "INITIATED", " loan migration booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);

    }


    private void processPaymentRepayment(LoanModel loanModel, LoanUploadModel loanUploadModel,
                                         ProductResponseDto product, List<LoanRepaymentScheduleModel> loanRepaymentScheduleDtos, EocDateChangeResponse.Value businessData) {

        try {
            for (LoanRepaymentScheduleModel loanRepaymentScheduleDto : loanRepaymentScheduleDtos) {
                if(loanRepaymentScheduleDto.getPaymentStatus().equals(LoanRepaymentStatus.PAID)) {
                    processRepayment(loanModel, loanUploadModel, loanRepaymentScheduleDto, product, businessData);
//                processInterestPayment(loanModel, loanUploadModel, loanRepaymentScheduleDto, product);
                }
            }

        } catch (Exception ex) {
//            throw new LoanRestructuringException(
//                    String.format("Oops! We encountered processing disbursement - %s %s", loanModel.getLoanId(), ex.getMessage()),
//                    HttpStatus.INTERNAL_SERVER_ERROR);
            log.info("processPaymentRepayment - Error processing loan repayments for Loan ID = {}: {}", loanModel.getLoanId(), ex.getMessage());
        }

    }



    private void processLoanDisbursement(LoanModel loanModel, LoanUploadModel loanUploadModel, EocDateChangeResponse.Value businessData,  ProductResponseDto product) {

        try {
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    product.getResponseData().getAccountingEntries(),
                    AccountEventEnum.Disbursement);
            AtomicReference<String> creditAccount = new AtomicReference<>("");
            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Credit")) {
                    creditAccount.set(ledger.getAccountNumber());
                }
            });

            String narration = "Principal Disbursement - " + loanModel.getAcctNo();
            TransactionJournalDto buildCustomerJournalDto = buildCustomerJournalDto(loanModel,
                    creditAccount.get(),
                    loanModel.getLoanAccount(),
                    narration, loanModel.getPrincipal(), loanModel.getCurrency(), businessData);
            postJournalEntry(buildCustomerJournalDto);
        }catch (Exception exception) {
            log.error("processLoanDisbursement - Error processing disbursement for loan account {}: {}", loanModel.getAcctNo(), exception.getMessage());
        }

    }


    private void processRepayment(LoanModel loanModel, LoanUploadModel loanUploadModel,
                                  LoanRepaymentScheduleModel loanRepaymentScheduleModel,
                                  ProductResponseDto product,
                                  EocDateChangeResponse.Value businessData) {


        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                product.getResponseData().getAccountingEntries(),
                AccountEventEnum.Disbursement);
        AtomicReference<String> debitAccount = new AtomicReference<>("");
        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
            if (ledger.getType().equalsIgnoreCase("Credit")) {
                debitAccount.set(ledger.getAccountNumber());
            }
        });

        //principal repayment (Credit)
        debitEntries.add(TransactionJournalDto.DebitEntries.builder()
                .debitAccountNumber(debitAccount.get())
                .debitNarration("Principal Repayment - " + loanModel.getAcctNo())
                .transactionCategory(2)
                .transactionSubSource(32)
                .debitAmount(roundBigDecimalAmount(loanRepaymentScheduleModel.getPrincipal()))
                .build());


        // principal repayment
        creditEntries.add(TransactionJournalDto.CreditEntries.builder()
                .creditAccountNumber(loanModel.getLoanAccount())
                .creditNarration("Principal Repayment - " + loanModel.getAcctNo())
                .transactionCategory(2)
                .transactionSubSource(32)
                .creditAmount(roundBigDecimalAmount(loanRepaymentScheduleModel.getPrincipal()))
                .build());



        debitEntries.add(TransactionJournalDto.DebitEntries.builder()
                .debitAccountNumber(debitAccount.get())
                .debitNarration("Interest Repayment - " + loanModel.getAcctNo())
                .transactionCategory(2)
                .transactionSubSource(32)
                .debitAmount(roundBigDecimalAmount(loanRepaymentScheduleModel.getInterest()))
                .build());




        AtomicReference<String> interestCreditAccount = new AtomicReference<>("");
        Optional<AccountingEntryDto> interestAccountingEntry = CommonUtil.findAccountingEntryByEventName(
                product.getResponseData().getAccountingEntries(),
                AccountEventEnum.InterestRepayment);
        interestAccountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
            if (ledger.getType().equalsIgnoreCase("Credit")) {
                interestCreditAccount.set(ledger.getAccountNumber());
            }
        });
        creditEntries.add(TransactionJournalDto.CreditEntries.builder()
                .creditAccountNumber(interestCreditAccount.get())
                .creditNarration("Interest Repayment - " + loanModel.getAcctNo())
                .transactionCategory(2)
                .transactionSubSource(32)
                .creditAmount(roundBigDecimalAmount(loanRepaymentScheduleModel.getInterest()))
                .build());



        TransactionJournalDto journalDto = TransactionJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(SYSTEM_NAME)
                .approvedBy(SYSTEM_NAME)
                .transactionSource(11)
                .transactionSubSource(32)
                .transactionCategory(2)
                .initiatedByBranchCode("HQ")
                .approvedByBranchCode("HQ")
                .thirdPartySource(SYSTEM_NAME)
                .channelId("EOC_001")
                .currencyCode(loanModel.getCurrency())
                .approvedDate(getUTCDateTimeStamp())
                .initiatedDate(getUTCDateTimeStamp())
                .valueDate(businessData.getDate())
                .creditEntries(creditEntries)
                .debitEntries(debitEntries)
                .build();
        try {


            JournalResponseStatus journalStatusResponse = postJournalEntry(journalDto);
            if (journalStatusResponse == null || !journalStatusResponse.is_posting_success()) {
                log.error("Journal posting failed for loan account: {}", loanModel.getAcctNo());
                throw new RuntimeException("Failed to post journal entry");
            }
            if (journalStatusResponse != null && journalStatusResponse.is_posting_success()) {
                loanRepaymentScheduleModel.setPrincipalPaid(loanRepaymentScheduleModel.getPrincipal());
                loanRepaymentScheduleModel.setInterestPaid((loanRepaymentScheduleModel.getInterest()));
                loanRepaymentScheduleRepository.save(loanRepaymentScheduleModel);

            }
        }catch (Exception exception) {
            log.error("Error processing repayment for loan account {}: {}", loanModel.getAcctNo(), exception.getMessage());
            throw new RuntimeException("Error processing repayment: " + exception.getMessage());
        }

    }


    @SneakyThrows
    public JournalResponseStatus postJournalEntry(TransactionJournalDto transactionJournalDto) {

        JournalResponseStatus journalResponseStatus;
        String errors = null;
        String token =  "Bearer " + this.accessToken;
        String requestId = transactionJournalDto.getRequestId();
        ResponseEntity<String> response;
        try {
            log.info("postJournalEntry() invoked with payload: {}", mapper.writeValueAsString(transactionJournalDto));
            log.info("Credit account number used:{}", transactionJournalDto.getCreditEntries().get(0).getCreditAccountNumber());
            log.info("Debit account number used:{}", transactionJournalDto.getDebitEntries().get(0).getDebitAccountNumber());
            response = transactionJournalCreatorClient.createTransactionJournalEntry(transactionJournalDto, token);

            JsonNode journalResponseNode = getJsonNode(response);

            log.info("postJournalEntry() received response: {}", response.getBody());

            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            errors = journalResponseNode.has("Errors") ? "Errors" : "errors";
            String errorMessage = journalResponseNode.has("ErrorMessage") ? "ErrorMessage" : "errorMessage";
            String value = journalResponseNode.has("Value") ? "Value" : "value";
            String transactionId = journalResponseNode.has("TransactionId") ? "TransactionId" : "transactionId";
            String journalTransactionId  = "";

            if (journalResponseNode.get(isSuccessLabel).asBoolean()) {
                journalTransactionId = journalResponseNode.get(value).get(transactionId).asText();
                log.info("Journal posted successfully: Success code: {} Response Message Body: {}", response.getStatusCode(), response.getBody());
            }
            journalResponseStatus = JournalResponseStatus.builder()
                    .transactionId(journalTransactionId)
                    .is_posting_success(journalResponseNode.get(isSuccessLabel).asBoolean())
                    .journal_response_body(journalResponseNode.toString())
                    .error_message(errors)
                    .build();

        } catch (Exception exception) {
            log.error("An error occurred while trying to post journal transaction: Exception details: {},  {}", (StringUtils.isEmpty(errors) ? exception.getLocalizedMessage() : errors), mapper.writeValueAsString(transactionJournalDto));
            throw exception;
        }
        return journalResponseStatus;
    }


    private void  logRepayment(LoanModel loanModel, LoanRepaymentScheduleModel loanRepaymentScheduleModel) {
        log.info("Processed repayment for Loan Account: {}, Schedule ID: {}, Principal Paid: {}, Interest Paid: {}",
                loanModel.getAcctNo(),
                loanRepaymentScheduleModel.getId(),
                loanRepaymentScheduleModel.getPrincipalPaid(),
                loanRepaymentScheduleModel.getInterestPaid());
    }

    private JsonNode getJsonNode(ResponseEntity<String> customerJournalDtoResponse) {
        JsonNode journalResponseNode;
        try {
            journalResponseNode = mapper.readTree(customerJournalDtoResponse.getBody());
        } catch (Exception exception) {
            throw new UnProcessableEntityException("An error occurred while " +
                    "reading journal response . Exception details: " + exception.getMessage());
        }
        return journalResponseNode;
    }



    private void saveJournalPostRepay(LoanModel loanModel, LoanRepaymentScheduleModel loanRepaymentScheduleModel,
                                      JournalResponseStatus journalStatusResponse, TransactionJournalDto buildCustomerJournalDto,
                                      TransactionJournalDto.CreditEntries creditEntries,
                                      TransactionJournalDto.DebitEntries debitEntries ) {


        JournalPostRepayModel journalPost = new JournalPostRepayModel();
        journalPost.setLoanId(loanModel.getLoanId());
        journalPost.setScheduleId(loanRepaymentScheduleModel.getId());
        journalPost.setLmRunId(buildCustomerJournalDto.getRequestId());
        journalPost.setBatchId(buildCustomerJournalDto.getRequestId());
        journalPost.setGroupReqId(buildCustomerJournalDto.getRequestId());
        journalPost.setRequestId(buildCustomerJournalDto.getRequestId());
        journalPost.setSingleRequestId(buildCustomerJournalDto.getRequestId());
        journalPost.setPostItemType(loanRepaymentScheduleModel.getInterest().compareTo(BigDecimal.ZERO) > 0
                ? PostItem.INTEREST : PostItem.PRINCIPAL);
        journalPost.setRepaymentType("");
        journalPost.setLienRequestId(null);
        journalPost.setInitiatedByBranchCode(buildCustomerJournalDto.getInitiatedByBranchCode() != null
                ? buildCustomerJournalDto.getInitiatedByBranchCode() : "HQ");
        journalPost.setApprovedByBranchCode(buildCustomerJournalDto.getApprovedByBranchCode() != null
                ? buildCustomerJournalDto.getApprovedByBranchCode() : "HQ");
        journalPost.setBranchCode(loanModel.getCustomerBranch() != null ? loanModel.getCustomerBranch() : "");
        journalPost.setDebitAccountNumber(debitEntries.getDebitAccountNumber());
        journalPost.setDebitNarration(debitEntries.getDebitNarration());
        journalPost.setCreditAccountNumber(creditEntries.getCreditAccountNumber());
        journalPost.setCreditNarration(creditEntries.getCreditNarration());
        journalPost.setDebitAmount(debitEntries.getDebitAmount());
        journalPost.setCreditAmount(creditEntries.getCreditAmount());
        journalPost.setOwedAmount(loanRepaymentScheduleModel.getPrincipal().add(loanRepaymentScheduleModel.getInterest()));
        journalPost.setCurrency(buildCustomerJournalDto.getCurrencyCode() != null ? buildCustomerJournalDto.getCurrencyCode() : loanModel.getCurrency());
        journalPost.setLoanContractId(loanModel.getAcctNo() != null ? loanModel.getAcctNo() : "");
        journalPost.setAvailableBalance(null);
        journalPost.setCurrentAvailableBalance(null);
        journalPost.setFundsSwept(false);
        journalPost.setBatchPostStatus( BatchPostStatus.SUCCESS);
        journalPost.setWebHookStatus(WebHookStatus.SUCCESS);
        journalPost.setPostProcess(PostProcess.SINGLE_POSTING);
        journalPost.setResponseMessage(journalStatusResponse != null && journalStatusResponse.getResponseDescription() != null
                ? journalStatusResponse.getResponseDescription() : "");
        journalPost.setStatusResponseMessage(journalStatusResponse != null && journalStatusResponse.getResponseCode() != null
                ? journalStatusResponse.getResponseCode() : "");
        journalPost.setSingleStatusResponseMessage("");
        journalPost.setSingleResponseMessage("");
        journalPost.setResponseCode(journalStatusResponse != null && journalStatusResponse.getResponseCode() != null
                ? journalStatusResponse.getResponseCode() : "");
        journalPost.setResponseErrorMessage(journalStatusResponse != null && journalStatusResponse.getError_message() != null
                ? journalStatusResponse.getError_message() : "");
        journalPost.setResponseDescription(journalStatusResponse != null && journalStatusResponse.getError_message() != null
                ? journalStatusResponse.getResponseDescription() : "");

        journalPost.setPostedCount(journalStatusResponse != null && journalStatusResponse.is_posting_success() ? 1 : 0);
        journalPost.setPaymentStatus(journalStatusResponse != null && journalStatusResponse.is_posting_success());
        journalPost.setHasUpdatedSchedule(true);
        journalPost.setLastBatchItem(false);
        journalPost.setStatusCount(1);

        LocalDateTime now = LocalDateTime.now();
        journalPost.setDateCreated(now);
        journalPost.setLmPostedDate(LocalDateTime.parse(buildCustomerJournalDto.getValueDate()));
        journalPost.setUpdatedDate(now);
        journalPost.setLmPostedRespDate(journalStatusResponse != null ? now : null);
        journalPost.setLmCobDate("");
        journalPostingRepository.save(journalPost);
    }




    private TransactionJournalDto buildCustomerJournalDto(LoanModel loanModel, String creditAccount, String debitAccount,
                                                          String narration, BigDecimal amount, String currency,
                                                          EocDateChangeResponse.Value businessData) {
        TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                .creditAccountNumber(creditAccount)
                .creditNarration(narration)
                .transactionCategory(2)
                .transactionSubSource(32)
                .creditAmount(roundBigDecimalAmount(amount))
                .build();

        TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
                .debitAccountNumber(debitAccount)
                .debitNarration(narration)
                .transactionCategory(2)
                .transactionSubSource(32)
                .debitAmount(roundBigDecimalAmount(amount))
                .build();

        return TransactionJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(SYSTEM_NAME)
                .approvedBy(SYSTEM_NAME)
                .transactionSource(11)
                .transactionSubSource(32)
                .transactionCategory(2)
                .initiatedByBranchCode("HQ")
                .approvedByBranchCode("HQ")
                .thirdPartySource(SYSTEM_NAME)
                .channelId("EOC_001")
                .currencyCode(currency)
                .approvedDate(getUTCDateTimeStamp())
                .initiatedDate(getUTCDateTimeStamp())
                .valueDate(businessData.getDate())
                .creditEntries(List.of(creditEntry))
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


    private List<LoanRepaymentScheduleModel> generateRepaymentSchedule(UUID loanId, LoanModel loanModel, Integer repaymentCount, LoanUploadModel loanUploadModel) {
        BigDecimal initialInterestRate = loanUploadModel.getInitialInterestRate() == null ? BigDecimal.ZERO : BigDecimal.valueOf(loanUploadModel.getInitialInterestRate());
        Integer durration = loanUploadModel.getInitialInterestRateDuration() == null ? 0 : loanUploadModel.getInitialInterestRateDuration() - 1;
        List<LoanRepaymentScheduleDto> scheduleDtos =
                uploadRepaymentScheduleService.generateLoanRepaymentScheduleUpload(this.userProfile, loanModel, loanUploadModel.getEndDate(), initialInterestRate, durration);
        
        // Validate that repaymentCount doesn't exceed total schedules
        if (repaymentCount != null && repaymentCount > 0 && repaymentCount > scheduleDtos.size()) {
            String errorMessage = String.format(
                    "Repayment count (%d) cannot exceed total number of schedules (%d) for loan %s",
                    repaymentCount, scheduleDtos.size(), loanId);
            log.error("generateRepaymentSchedule - {}", errorMessage);
            throw new BadRequestException(errorMessage);
        }
        
        List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = new ArrayList<>();
        if(propConfigs.isMergeMigratedLoans()) {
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
                    setSchedule(model, dto);
                    loanRepaymentScheduleModels.add(model);
                }
            }

            if (repaymentCount != null && repaymentCount > 0) {
                LoanRepaymentScheduleModel paidModel = new LoanRepaymentScheduleModel();
                setLastPaidSchedule(scheduleDtos, repaymentCount, paidModel);
                paidModel.setPrincipal(totalPrincipal);
                paidModel.setTotalAmount(totalAmount);
                paidModel.setInterest(totalInterest);
                paidModel.setInterestAccrued(totalAccruedInterest);
                paidModel.setDeferredInterest(totalDeferredInterest);
                paidModel.setPeriodsInDay(totalDaysInPeriod);
                paidModel.setOpeningPrincipalBalance(totalOpeningPrincipal);
                loanRepaymentScheduleModels.add(0, paidModel);
            }

            loanRepaymentScheduleModels = loanRepaymentScheduleRepository.saveAll(loanRepaymentScheduleModels);
        } else {
            int index = 0;
            for (LoanRepaymentScheduleDto dto : scheduleDtos) {
                LoanRepaymentScheduleModel model = new LoanRepaymentScheduleModel();
                setSchedule(model, dto);

                if (repaymentCount != null && repaymentCount > 0 && index < repaymentCount) {
                    model.setPaymentStatus(LoanRepaymentStatus.PAID);
                    // Mark fully paid date – use schedule due date if available, otherwise today's date
                    if (dto.getDueDate() != null) {
                        model.setDateFullyPaid(dto.getDueDate());
                    } else {
                        model.setDateFullyPaid(LocalDate.from(LocalDateTime.now()));
                    }
                }

                loanRepaymentScheduleModels.add(model);
                index++;
            }

            loanRepaymentScheduleModels = loanRepaymentScheduleRepository.saveAll(loanRepaymentScheduleModels);
        }
        return loanRepaymentScheduleModels;
    }


    private void setSchedule( LoanRepaymentScheduleModel model, LoanRepaymentScheduleDto dto ) {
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
    }

    private  void setLastPaidSchedule(List<LoanRepaymentScheduleDto> scheduleDtos, Integer repaymentCount, LoanRepaymentScheduleModel paidModel) {
        LoanRepaymentScheduleDto firstDto = scheduleDtos.get(0);
        LoanRepaymentScheduleDto lastPaidDto = scheduleDtos.get(repaymentCount - 1);
        paidModel.setGracePeriod(lastPaidDto.getGracePeriod());
        paidModel.setScheduleStartDate(firstDto.getScheduleStartDate());
        paidModel.setDueDate(lastPaidDto.getDueDate());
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

        paidModel.setOutstandingPrincipalBalance(lastPaidDto.getOutstandingPrincialBalance());

    }


    private LoanRequestModel changeLoanObjectStatusToApproved(LoanActivityState loanActivityState, String comment, UserProfileDto user, LoanRequestModel existingLoanRequest, PropConfigs propConfigs, List<String> errors) {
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
            AccountOpeningResponseDto accountOpeningResponse = accountOpeningClient.openInternalAccount(accountOpeningRequestDto, this.accessToken).getBody();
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

    private void validateInterestRate(BigDecimal interest, ProductResponseDto product, UUID productId, List<String> errors) {
        if (product == null || product.getResponseData() == null) {
            return;
        }
        
        BigDecimal minInterestRate = product.getResponseData().getMinInterestRate();
        BigDecimal maxInterestRate = product.getResponseData().getMaxInterestRate();
        
        if (minInterestRate != null && maxInterestRate != null) {
            if (interest.compareTo(minInterestRate) < 0 || interest.compareTo(maxInterestRate) > 0) {
                errors.add(String.format("Interest rate %.2f%% is outside the allowed range [%.2f%%, %.2f%%] for product %s",
                        interest, minInterestRate, maxInterestRate, productId));
            }
        } else if (minInterestRate != null && interest.compareTo(minInterestRate) < 0) {
            errors.add(String.format("Interest rate %.2f%% is below the minimum allowed rate %.2f%% for product %s",
                    interest, minInterestRate, productId));
        } else if (maxInterestRate != null && interest.compareTo(maxInterestRate) > 0) {
            errors.add(String.format("Interest rate %.2f%% exceeds the maximum allowed rate %.2f%% for product %s",
                    interest, maxInterestRate, productId));
        }
    }

    private CustomerEnquiriesProfileResponseDto.CustomerProfileDto validateCustomerKYCProfile(String customerId, List<String> errors) {
        CustomerEnquiriesProfileResponseDto.CustomerProfileDto customerProfileDto = null;
        try {
            customerProfileDto = customerEnquiriesProfileRetrieverService
                    .retrieveCustomerProfile(customerId);
        } catch (Exception ex) {
            errors.add("unable to retrieve customer details for customer id " + customerId + " " + ex.getMessage()) ;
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
                "bullet_type", "repayment_start_date", "booking_date", "rate_change_effective_schedule_number",
                "initial_interest_rate"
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
