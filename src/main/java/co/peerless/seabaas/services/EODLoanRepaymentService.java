package co.peerless.seabaas.services;

import co.peerless.seabaas.client.account.fundsmanagement.LienManagementService;
import co.peerless.seabaas.client.account.fundsmanagement.PlaceLienRequestDto;
import co.peerless.seabaas.client.account.fundsmanagement.PlaceLienResponseDto;
import co.peerless.seabaas.client.account.fundsmanagement.RemoveLienRequestDto;
import co.peerless.seabaas.client.account.fundsmanagement.RemoveLienResponseDto;
import co.peerless.seabaas.client.account.management.AccountManagementClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.charge.ChargeDetailRetriever;
import co.peerless.seabaas.client.customer.management.CustomerProductDto;
import co.peerless.seabaas.client.customer.management.CustomerProfileResponseDto;
import co.peerless.seabaas.client.customer.management.CustomerProfileRetrieverService;
import co.peerless.seabaas.client.eod.ActivityLogging.EODActivityLoggingClient;
import co.peerless.seabaas.client.eod.EndofCycleNotification.EODActivityEndNotificationClient;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.tax.TaxDetailRetriever;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.AccountingEntryDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.EODEndNotificationDto;
import co.peerless.seabaas.dto.request.EODLogDataDto;
import co.peerless.seabaas.dto.request.EODLogDto;
import co.peerless.seabaas.dto.request.EODRepaymentLogObjectDto;
import co.peerless.seabaas.dto.request.EODRunTriggerDto;
import co.peerless.seabaas.dto.request.SingleLoanRepaymentRequestDto;
import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.request.TransactionJournalDto.CreditEntries;
import co.peerless.seabaas.dto.request.TransactionJournalDto.DebitEntries;
import co.peerless.seabaas.dto.request.UpdateActivityRunStatusRequestDto;
import co.peerless.seabaas.dto.response.ChargeAndTaxResponse;
import co.peerless.seabaas.dto.response.ChargeResponseBodyDto;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import co.peerless.seabaas.dto.response.TaxResponseBodyDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.ChargeAndTaxApplicableType;
import co.peerless.seabaas.enums.EODStatusEnum;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.LoanRepaymentException;
import co.peerless.seabaas.model.lms.EODRepaymentRecordModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.OverPaymentScheduleModel;
import co.peerless.seabaas.repository.lms.EODRepaymentRecordRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.OverPaymentScheduleRepository;
import co.peerless.seabaas.services.model.RepaymentProcessingResult;
import co.peerless.seabaas.services.model.RepaymentTransactionProcessingResult;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.Constants;
import co.peerless.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import org.apache.commons.lang.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.findAccountLedgerByLedgerType;
import static co.peerless.seabaas.util.CommonUtil.getCurrentUserToken;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.Constants.EOC_KAFKA_TOPIC;
import static co.peerless.seabaas.util.Constants.EOD_LOAN_REPAYMENTS;
import static co.peerless.seabaas.util.Constants.LIEN_BRANCH_CODE;
import static co.peerless.seabaas.util.Constants.POSTED_CHARGE_AMOUNT;
import static co.peerless.seabaas.util.Constants.POSTED_TAX_AMOUNT;
import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;
import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStampAt2AM;

/**
 * Service class responsible for handling end-of-day (EOD) loan repayments.
 * <p>
 * This service is responsible for processing loan repayments that are due at the end of each business day.
 * It includes updating loan balances, applying repayments to the outstanding principal or interest,
 * and handling any overdue repayments that need to be processed. This service ensures that loan accounts
 * are updated correctly and timely based on repayment schedules and other business rules.
 * </p>
 **/
@Service
public class EODLoanRepaymentService {
//        private final Logger log = LoggerFactory.getLogger(this.getClass());
        @Autowired
        private LoggerUtil log;
        private final EODRepaymentRecordRepository eodRecordRepository;
        private final LoanRepository loanRepository;
        private final LoanDisbursementService loanDisbursementService;
        private final RetrieveProductCreditFactoryDetails productDetails;
        private final AccountRetrieverClient accountRetrieverClient;
        private final AccountManagementClient accountManagementClient;

        private final CustomerProfileRetrieverService customerProfileRetrieverService;
        private final EODActivityLoggingClient eodActivityLoggingClient;
        private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
        private final EODActivityEndNotificationClient eoDActivityEndNotificationClient;
        private final TaxDetailRetriever taxDetailRetriever;
        private final ChargeDetailRetriever chargeDetailsRetriever;
        private final ObjectMapper objectMapper;
        private final KafkaProducerService kafkaProducer;
        private final OverPaymentScheduleRepository overPaymentScheduleRepository;

        private final String CHANNEL_ID = "EOC_001";

        private final LienManagementService lienManagementService;
        int totalRepaymentCount = 0;
        int totalRepaymentProcessedCount = 0;
        int totalRepaymentSuccessCount = 0;
        int totalRepaymentFailedCount = 0;
        int totalRepaymentSkippedCount = 0;



        @Autowired
        @Qualifier("eodAsyncExecutor")
        private AsyncTaskExecutor eodAsyncExecutor;

        public EODLoanRepaymentService(EODRepaymentRecordRepository eodRecordRepository,
                                       LoanRepository loanRepository, LoanDisbursementService loanDisbursementService,
                                       RetrieveProductCreditFactoryDetails productDetails,
                                       AccountRetrieverClient accountRetrieverClient,
                                       AccountManagementClient accountManagementClient,
                                       EODActivityLoggingClient eodActivityLoggingClient,
                                       ObjectMapper objectMapper, EODActivityEndNotificationClient eoDActivityEndNotificationClient,
                                       LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                                       CustomerProfileRetrieverService customerProfileRetrieverService,
                                       TaxDetailRetriever taxDetailRetriever, ChargeDetailRetriever chargeDetailsRetriever, KafkaProducerService kafkaProducer,
                                       LienManagementService lienManagementService,
                                       OverPaymentScheduleRepository overPaymentScheduleRepository) {
                this.eodRecordRepository = eodRecordRepository;
                this.loanRepository = loanRepository;
                this.loanDisbursementService = loanDisbursementService;
                this.productDetails = productDetails;
                this.accountRetrieverClient = accountRetrieverClient;
                this.accountManagementClient = accountManagementClient;
                this.eodActivityLoggingClient = eodActivityLoggingClient;
                this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
                this.taxDetailRetriever = taxDetailRetriever;
                this.chargeDetailsRetriever = chargeDetailsRetriever;
                this.objectMapper = objectMapper;
                this.eoDActivityEndNotificationClient = eoDActivityEndNotificationClient;
                this.customerProfileRetrieverService = customerProfileRetrieverService;
                this.kafkaProducer = kafkaProducer;
                this.lienManagementService = lienManagementService;
                this.overPaymentScheduleRepository = overPaymentScheduleRepository;
        }

        public void processEODForDueRepayments(List<LoanRepaymentScheduleModel> dueLoanRepayments,
                                               EODRunTriggerDto eodRunTriggerDto, Map<UUID, ProductResponseDto> inMemoryProductCache, Boolean isLast) {

                log.info("Inside processEODForDueRepayments");
                try {

                        String token = getCurrentUserToken();

                        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();



                        EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto,
                                        dueLoanRepayments.size(), EOD_LOAN_REPAYMENTS);

                        totalRepaymentCount = dueLoanRepayments.size();

                        log.info("EodActivitiesService | LOANS DUE FOR REPAYMENT | COUNT [{}]",
                                        dueLoanRepayments.size());

                        final int[] count = {0};

                        List<CompletableFuture<Void>> futures = new ArrayList<>();


//                        Map<UUID, List<LoanRepaymentScheduleModel>> dueLoanRepaymentsByLoanId = dueLoanRepayments
//                                .stream()
//                                .peek(loanRepaymentSchedule -> {
//                                    try {
//                                        removeLienBeforeRepayment(loanRepaymentSchedule, userProfile);
//                                    } catch (JsonProcessingException e) {
//                                        throw new RuntimeException(e);
//                                    }
//                                })
//                                .collect(Collectors.groupingBy(LoanRepaymentScheduleModel::getLoanId,
//                                        Collectors.collectingAndThen(Collectors.toList(),
//                                                list -> list.stream()
//                                                        .sorted(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate))
//                                                        .collect(Collectors.toList()))));

                        // Clean and group schedules
                        Map<UUID, List<LoanRepaymentScheduleModel>> dueLoanRepaymentsByLoanId =
                                prepareLoanRepaymentsGroupedByLoanId(dueLoanRepayments, userProfile);

                        // Process by loan id to prevent concurrent modification on the same loan
                        for (Map.Entry<UUID, List<LoanRepaymentScheduleModel>> entry : dueLoanRepaymentsByLoanId
                                        .entrySet()) {
                                log.info("inside for loop for dueLoanRepaymentsByLoanId");
                                CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {

                                        UUID loanId = entry.getKey();

                                        List<LoanRepaymentScheduleModel> dueLoanRepaymentForLoanId = entry.getValue();

                                        for (LoanRepaymentScheduleModel dueLoanRepayment : dueLoanRepaymentForLoanId) {
                                                log.info("Inside dueLoanRepaymentForLoanId for the second loop to pick single schedule");

                                                boolean executorIsLast = isLast || (dueLoanRepayments.size() - (count[0] + 1) == 0 && dueLoanRepayments.size() > 1);

                                                LoanModel loan = loanRepository.findByLoanId(loanId).orElse(null);

                                                try {

                                                        if (loan == null) {
                                                                throw new LoanRepaymentException(String.format(
                                                                        "Loan contract for Loan id %s with repayment schedule id: %s not found",
                                                                        dueLoanRepayment.getLoanId(),
                                                                        dueLoanRepayment.getId()));
                                                        }

                                                        ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                                                                .fetchAccountDetails(loan.getRepaymentAcct(),
                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                token));

                                                        RepaymentProcessingResult repaymentResult = processRepayment(
                                                                dueLoanRepayment, token, accountDetails, inMemoryProductCache, eodRunTriggerDto.getCobDate());

                                                        EODRepaymentLogObjectDto eodLogObjectDto;

                                                        EODLogDataDto eodLogDataDto = new EODLogDataDto();
                                                        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                                        eodLogObjectDto = EODRepaymentLogObjectDto.builder()
                                                                .loanId(loan.getLoanId() != null
                                                                        ? loan.getLoanId().toString()
                                                                        : "")
                                                                .loanAccountNumber(loan.getLoanAccount() != null
                                                                        ? loan.getLoanAccount()
                                                                        : "")
                                                                .repaymentAccountNumber(loan.getRepaymentAcct() != null
                                                                        ? loan.getRepaymentAcct()
                                                                        : "")
                                                                .totalRepaymentAmount(repaymentResult
                                                                        .getTotalRepaymentAmount())
                                                                .principalRepaymentAmount(repaymentResult
                                                                        .getPrincipalRepaymentAmount())
                                                                .interestRepaymentAmount(repaymentResult
                                                                        .getInterestRepaymentAmount())
                                                                .penaltyRepaymentAmount(repaymentResult
                                                                        .getPenaltyRepaymentAmount())
                                                                .repaymentAccountBalance(repaymentResult
                                                                        .getRepaymentAccountBalance())
                                                                .build();

                                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                                        // Let's use this for accruals for now
                                                        // We always want to try and debit the customer's account
                                                        // loan.setLastEodDate(LocalDateTime.now());
                                                        //loanRepository.save(loan);

                                                        EODRepaymentRecordModel eodRepaymentRecord = new EODRepaymentRecordModel();
                                                        eodRepaymentRecord.setLoanId(dueLoanRepayment.getLoanId());
                                                        eodRepaymentRecord.setRepaymentDate(LocalDateTime.now());
                                                        eodRepaymentRecord.setRepaymentScheduleId(dueLoanRepayment.getId());
                                                        eodRepaymentRecord.setAmount(repaymentResult.isFullPayment() ? dueLoanRepayment.getTotalAmount() : repaymentResult.getRepaymentAccountBalance());
                                                        eodRepaymentRecord.setStatus(repaymentResult.getStatus().getReturnedStatus());
                                                        eodRepaymentRecord.setDescription(objectMapper.writeValueAsString(repaymentResult));
                                                        eodRecordRepository.save(eodRepaymentRecord);

                                                        eodLogDataDto.setActivityStatus(repaymentResult.getStatus().getReturnedStatus());
                                                        eodLogDataDto.setTotalSuccessful(1);
                                                        eodLogDataDto.setLogMessage(String.format("Loan Repayment for %s: %s",

                                                        loan.getLoanAccount(), repaymentResult.getMessage()));
                                                        eodLogDataDto.setHasActivityRunEnded(executorIsLast);
                                                        eodLogDataDto.setActivityName(EOD_LOAN_REPAYMENTS);
                                                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                                        logEODActivity(eodLogDataDto, executorIsLast);

                                                        totalRepaymentSuccessCount += 1;
                                                        

                                                } catch (Exception e) {

                                                        String eodErrorMessage = CommonUtil.getStackTraceAsString(e, 10);

                                                        EODLogDataDto eodLogDataDto = new EODLogDataDto();

                                                        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                                        log.error("EodActivitiesService | Error processing repayment for loan ID ["
                                                                        + dueLoanRepayment.getLoanId() + "]",
                                                                e);

                                                        EODRepaymentRecordModel eodRepaymentRecord = new EODRepaymentRecordModel();
                                                        eodRepaymentRecord.setLoanId(dueLoanRepayment.getLoanId());
                                                        eodRepaymentRecord.setRepaymentDate(LocalDateTime.now());
                                                        eodRepaymentRecord.setRepaymentScheduleId(dueLoanRepayment.getId());
                                                        eodRepaymentRecord.setAmount(dueLoanRepayment.getTotalAmount());
                                                        eodRepaymentRecord.setStatus(EODStatusEnum.Failed.name());
                                                        eodRepaymentRecord.setDescription(eodErrorMessage);
                                                        eodRecordRepository.save(eodRepaymentRecord);

                                                        EODRepaymentLogObjectDto eodLogObjectDto = EODRepaymentLogObjectDto
                                                                .builder()
                                                                .loanId(loan != null && loan.getLoanAccount() != null
                                                                        ? loan.getLoanAccount()
                                                                        : dueLoanRepayment.getLoanId()
                                                                        .toString())
                                                                .reasonForFailure(eodErrorMessage)
                                                                .build();
                                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                                        eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                                                        eodLogDataDto.setTotalFailed(1);
                                                        eodLogDataDto.setLogMessage(String.format(
                                                                "Error processing Repayment for %s: %s",
                                                                loan != null ? loan.getLoanAccount()
                                                                        : dueLoanRepayment.getLoanId(), eodErrorMessage));

                                                        eodLogDataDto.setHasActivityRunEnded(executorIsLast);

                                                        eodLogDataDto.setActivityName(EOD_LOAN_REPAYMENTS);
                                                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                                        logEODActivity(eodLogDataDto, executorIsLast);

                                                        totalRepaymentFailedCount += 1;

                                                } finally {
                                                        count[0] += 1;
                                                        totalRepaymentProcessedCount += 1;
                                                }
                                        }
                                });
                                futures.add(future);
                        }
                        // Wait for all futures to complete
                        CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

                        allOf.join();  // This will block until all futures are complete
                        log.info("executing EODLoanRepaymentService | processEODForDueRepayments | all loan repayments have been now been processed");

                } catch (Exception ex) {
                        log.error("Error executing EODLoanRepaymentService | processEODForDueRepayments |", ex);
                }
        }

        private Map<UUID, List<LoanRepaymentScheduleModel>> prepareLoanRepaymentsGroupedByLoanId(
                List<LoanRepaymentScheduleModel> schedules, UserProfileDto userProfile) {

                log.info("Preparing loan repayments: removing liens and grouping by loan ID");
                List<LoanRepaymentScheduleModel> cleanedSchedules = new ArrayList<>(schedules.size()); // Pre-size the list

                int successCount = 0;
                int failureCount = 0;

                for (LoanRepaymentScheduleModel schedule : schedules) {
                        try {
                                removeLienBeforeRepayment(schedule, userProfile);
                                cleanedSchedules.add(schedule);
                                successCount++;
                        } catch (JsonProcessingException e) {
                                failureCount++;
                                log.error("Failed to remove lien before repayment for schedule id {}: {}",
                                        schedule.getId(), e.getMessage(), e);
                        }
                }

                log.info("Lien removal completed: {} successful, {} failed", successCount, failureCount);

                return cleanedSchedules.stream()
                        .collect(Collectors.groupingBy(
                                LoanRepaymentScheduleModel::getLoanId,
                                Collectors.collectingAndThen(Collectors.toList(),
                                        list -> list.stream()
                                                .sorted(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate))
                                                .collect(Collectors.toList()))
                        ));
        }

        private ResponseEntity<AccountRetrieverResponseDto> getAccountDetail(LoanModel loan, String token, LoanRepaymentScheduleModel schedule) {
                try {
                        log.info("Getting the account Details");
                        ResponseEntity<AccountRetrieverResponseDto> response = accountRetrieverClient.fetchAccountDetails(loan.getRepaymentAcct(),
                                CommonUtil.prependBearerToAccessToken(token));
                        log.info("Get Acct details of Repayment account - Repayment amount: {} | Loan Id: {} |  Response: {} ", loan.getRepaymentAcct(), loan.getLoanId(), objectMapper.writeValueAsString(response));
                        if (response == null || !response.hasBody() || response.getBody() == null
                                || response.getBody().getValue() == null) {
                                throw new LoanRepaymentException(
                                        String.format("Repayment Account %s for Loan Account: %s not found",
                                                loan.getRepaymentAcct(), loan.getLoanAccount()));
                        }
                        return response;
                } catch (Exception ex) {
                        log.info("An exception occurred here..");
                }
                log.error(String.format("Repayment Amount %s for Loan Account: %s not found",
                        schedule.getTotalAmount(), loan.getLoanAccount()));
                return null;
        }

        public List<RepaymentProcessingResult> triggerIndividualLoanRepayment(SingleLoanRepaymentRequestDto singleLoanRepaymentRequestDto) {

                List<RepaymentProcessingResult> repaymentProcessingResults = new ArrayList<>();

                // get loan details
                LoanModel loan = loanRepository.findByLoanId(singleLoanRepaymentRequestDto.getLoanId()).get();

                if(loan == null) {
                        throw new LoanRepaymentException("Loan not found: " + singleLoanRepaymentRequestDto.getLoanId());
                }

                ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                                                                .fetchAccountDetails(loan.getRepaymentAcct(),
                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                CommonUtil.getCurrentUserToken()));

                // get product details
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());

                if(productResponseDto == null) {
                        throw new LoanRepaymentException("Product not found: " + loan.getProductId());
                }

                Map<UUID, ProductResponseDto> inMemoryProductCache = new HashMap<>();
                inMemoryProductCache.put(loan.getProductId(), productResponseDto);


                // get loan repayment schedule list
                Optional<List<LoanRepaymentScheduleModel>> schedules = loanRepaymentScheduleRepository.findAllUnpaidScheduleByLoanId(singleLoanRepaymentRequestDto.getLoanId());

                if(schedules.isEmpty()) {
                        throw new LoanRepaymentException("No unpaid schedules found for loan: " + singleLoanRepaymentRequestDto.getLoanId());
                }

                // loop through the list and process each schedule
                for(LoanRepaymentScheduleModel schedule : schedules.get()) {
                        RepaymentProcessingResult repaymentProcessingResult = processRepayment(schedule, CommonUtil.getCurrentUserToken(), accountDetails, inMemoryProductCache, singleLoanRepaymentRequestDto.getRepaymentDate());
                        repaymentProcessingResults.add(repaymentProcessingResult);
                }

                return repaymentProcessingResults;
        }

        private RepaymentProcessingResult processRepayment(LoanRepaymentScheduleModel schedule, String accessToken,
                                                           ResponseEntity<AccountRetrieverResponseDto> accountDetails, Map<UUID, ProductResponseDto> inMemoryProductCache, LocalDate cobDate) {

                log.info("EodActivitiesService | Inside processRepayment | Processing repayment for loan ID [{}]", schedule.getLoanId());

                // String eodStatus = EODStatusEnum.Failed.name(); //Set to failed by default
                StringBuilder eodErrorMessage = new StringBuilder();

                LoanModel loan = loanRepository.findByLoanId(schedule.getLoanId()).get();

                BigDecimal customerAvailableBalance = BigDecimal.ZERO;

                RepaymentProcessingResult repaymentResult = RepaymentProcessingResult.builder()
                                .status(EODStatusEnum.Not_Processed) // Not processed by default
                                .build();

                if (schedule.getPaymentStatus() != LoanRepaymentStatus.PAID) {
                        BigDecimal totalPaid = schedule.getTotalAmountPaid() != null ? schedule.getTotalAmountPaid() : BigDecimal.ZERO;
                        BigDecimal totalAmount = schedule.getTotalAmount() != null ? schedule.getTotalAmount() : BigDecimal.ZERO;

                   if (totalPaid.compareTo(totalAmount) < 0) {
                           log.info("Total amount paid should be less than total amount. | totalAmountPaid:: {}  | totalAmount:: {}",
                                   totalPaid, totalAmount);

                        if (accountDetails == null || accountDetails.getBody() == null
                                        || accountDetails.getBody().getValue() == null) {
                                throw new LoanRepaymentException(
                                                String.format("Repayment Account %s for Loan Account: %s not found",
                                                                loan.getRepaymentAcct(), loan.getLoanAccount()));
                        }

                        AccountRetrieverResponseDto.AccountValue account = accountDetails.getBody().getValue();

                        customerAvailableBalance = account.getAvailableBalance()
                                        .subtract(account.getMinBalance());

                        repaymentResult.setRepaymentAccountBalance(customerAvailableBalance);


                        BigDecimal totalAmountPaid = BigDecimal.ZERO;

                        //Get total paid even if the proper fields are not populated.
                        if(schedule.getTotalAmountPaid() != null) {
                                totalAmountPaid = schedule.getTotalAmountPaid();
                        } else if(schedule.getPrincipalPaid() != null && schedule.getInterestPaid() != null) {
                                totalAmountPaid = schedule.getPrincipalPaid().add(schedule.getInterestPaid());
                                schedule.setTotalAmountPaid(totalAmountPaid);
                        } else if(schedule.getInterestPaid() != null) {
                                totalAmountPaid = schedule.getInterestPaid();
                                schedule.setTotalAmountPaid(totalAmountPaid);
                        } else if(schedule.getPrincipalPaid() != null) {
                                totalAmountPaid = schedule.getPrincipalPaid();
                                schedule.setTotalAmountPaid(totalAmountPaid);
                        }
//                        if(schedule.getPenaltyPaid() != null) {
//                                totalAmountPaid = totalAmountPaid.add(schedule.getPenaltyPaid());
//                                schedule.setTotalAmountPaid(totalAmountPaid);
//                        }

                        BigDecimal totalOwed = schedule.getTotalAmount().subtract(totalAmountPaid);

                        BigDecimal totalInterestOwed = schedule.getInterestPaid() != null
                                        ? schedule.getInterest().subtract(schedule.getInterestPaid())
                                        : schedule.getInterest();

                        BigDecimal totalPrincipalOwed = schedule.getPrincipalPaid() != null
                                        ? schedule.getPrincipal().subtract(schedule.getPrincipalPaid())
                                        : schedule.getPrincipal();

                        //Total lump sum repayment less penalty
                        BigDecimal totalRepaymentAmount = totalOwed;

                        BigDecimal totalPenalty = BigDecimal.ZERO;
                        // :TOOD Temp removal
                        // BigDecimal totalChargesOwed = BigDecimal.ZERO;
                        // BigDecimal totalTaxesOwed = BigDecimal.ZERO;
                        // BigDecimal totalTaxAppliedToChargesOnInterestRepayment = BigDecimal.ZERO;
                        // BigDecimal totalTaxAppliedToChargesOnInterestPrincipal = BigDecimal.ZERO;
                        Map<String, BigDecimal> postedTaxChargeResultMap = new HashMap<>();

                        ProductResponseDto productResponseDto = null;

                        if(inMemoryProductCache.containsKey(loan.getProductId())) {
                                productResponseDto = inMemoryProductCache.get(loan.getProductId());
                        } else {
                                productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());

                                inMemoryProductCache.put(loan.getProductId(), productResponseDto);
                        }

                        // :TODO Temp removal
                        // List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                        // List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                        //if (LoanRepaymentStatus.DUE == schedule.getPaymentStatus()) {
                                // :TODO Temp removal
                                // charges and taxes on interest repayments
                                /*
                                 * BigDecimal totalChargeAmountOnInterestRepayment = BigDecimal.ZERO;
                                 * BigDecimal totalTaxAmountOnInterestRepayment = BigDecimal.ZERO;
                                 *
                                 * if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                 * totalChargeAmountOnInterestRepayment = loanDisbursementService
                                 * .getTotalChargesAmountPerAccountEvent(
                                 * productResponseDto,
                                 * INTEREST_REPAYMENT,
                                 * roundBigDecimalAmount(
                                 * totalInterestOwed),
                                 * accessToken);
                                 * totalTaxAppliedToChargesOnInterestRepayment = loanDisbursementService
                                 * .getTotalTaxAppliedToChargesPerAccountEvent(
                                 * productResponseDto,
                                 * INTEREST_REPAYMENT,
                                 * roundBigDecimalAmount(
                                 * totalInterestOwed),
                                 * accessToken);
                                 * totalTaxAmountOnInterestRepayment = loanDisbursementService
                                 * .getTotalTaxAmountPerAccountEvent(
                                 * productResponseDto,
                                 * INTEREST_REPAYMENT,
                                 * roundBigDecimalAmount(
                                 * totalInterestOwed),
                                 * accessToken);
                                 * }
                                 * // charges and taxes on principal repayments
                                 * BigDecimal totalChargeAmountOnInterestPrincipal = BigDecimal.ZERO;
                                 * BigDecimal totalTaxAmountOnInterestPrincipal = BigDecimal.ZERO;
                                 * if (totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0) {
                                 * totalChargeAmountOnInterestPrincipal = loanDisbursementService
                                 * .getTotalChargesAmountPerAccountEvent(
                                 * productResponseDto,
                                 * PRINCIPAL_REPAYMENT,
                                 * roundBigDecimalAmount(
                                 * totalPrincipalOwed),
                                 * accessToken);
                                 * totalTaxAppliedToChargesOnInterestPrincipal = loanDisbursementService
                                 * .getTotalTaxAppliedToChargesPerAccountEvent(
                                 * productResponseDto,
                                 * PRINCIPAL_REPAYMENT,
                                 * roundBigDecimalAmount(
                                 * totalPrincipalOwed),
                                 * accessToken);
                                 * totalTaxAmountOnInterestPrincipal = loanDisbursementService
                                 * .getTotalTaxAmountPerAccountEvent(
                                 * productResponseDto,
                                 * PRINCIPAL_REPAYMENT,
                                 * roundBigDecimalAmount(
                                 * totalPrincipalOwed),
                                 * accessToken);
                                 * }
                                 *
                                 * totalTaxesOwed = totalTaxAppliedToChargesOnInterestRepayment
                                 * .add(totalTaxAmountOnInterestRepayment)
                                 * .add(totalTaxAppliedToChargesOnInterestPrincipal)
                                 * .add(totalTaxAmountOnInterestPrincipal);
                                 * totalChargesOwed = totalChargeAmountOnInterestRepayment
                                 * .add(totalChargeAmountOnInterestPrincipal);
                                 *
                                 * schedule.setFees(totalChargesOwed);
                                 * schedule.setTaxes(totalTaxesOwed);
                                 * schedule = loanRepaymentScheduleRepository.save(schedule);
                                 */
                        /*} else if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {

                                totalOwed = schedule.getTotalAmount().subtract(schedule.getTotalAmountPaid());
                                totalInterestOwed = schedule.getInterest().subtract(schedule.getInterestPaid());
                                totalPrincipalOwed = schedule.getPrincipal()
                                                .subtract(schedule.getPrincipalPaid());
                                // totalChargesOwed = schedule.getFees().subtract(schedule.getFeesPaid());
                                // totalTaxesOwed = schedule.getTaxes().subtract(schedule.getTaxesPaid());
                        } else */
                        if (schedule.getPaymentStatus() == LoanRepaymentStatus.LATE) {

                                totalPenalty = BigDecimal.ZERO;

                                if(schedule.getPenaltyPaid() != null && schedule.getPenalty() != null) {
                                        totalPenalty = schedule.getPenalty().subtract(schedule.getPenaltyPaid());
                                } else if(schedule.getPenalty() != null) {
                                        totalPenalty = schedule.getPenalty();
                                }
                        }


                        log.info("EodActivitiesService | Loan ID [{}] | Interest [{}] | Principal [{}]",
                                        loan.getLoanId(), totalInterestOwed,
                                        totalPrincipalOwed);

                        if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
                                totalOwed = totalOwed.add(totalPenalty);
                        }


                        if (customerAvailableBalance.compareTo(BigDecimal.ZERO) <= 0.0) {

                                log.info("EodActivitiesService | skipped : {} | Insufficient balance in customer account",
                                        loan.getRepaymentAcct());

                                repaymentResult.setStatus(EODStatusEnum.Not_Processed);
                                repaymentResult.appendMessage(String.format(
                                        "Insufficient balance in customer account %s | balance %.2f",
                                        loan.getRepaymentAcct(), account.getAvailableBalance()));

                                placeLiensForLoanOutstanding(totalOwed.abs(), cobDate, loan, schedule);
                        } else {

                                repaymentResult.setTotalRepaymentAmount(totalOwed);
                                repaymentResult.setPrincipalRepaymentAmount(totalPrincipalOwed);
                                repaymentResult.setInterestRepaymentAmount(totalInterestOwed);

                                //Apply set-off for relevant loans

                                if(totalOwed.compareTo(customerAvailableBalance) > 0 && RepaymentAccountSourceEnum.CUSTOMER_OTHER_ACCOUNT.equals(loan.getRepaymentSource())) {
                                        customerAvailableBalance = updateCustomerBalanceFromOtherSources(customerAvailableBalance, totalOwed, loan, schedule, cobDate);
                                }


                                // If there are taxes and charges owed... charge them first...
                                // NOTE: Comment out for now let's simplify things first
                                /*
                                 * BigDecimal totalOwedChargesAndTaxes = totalChargesOwed.add(totalTaxesOwed);
                                 *
                                 * if (totalOwedChargesAndTaxes.compareTo(BigDecimal.ZERO) > 0
                                 * && totalOwedChargesAndTaxes.compareTo(customerAvailableBalance) < 0) {
                                 * customerAvailableBalance =
                                 * customerAvailableBalance.subtract(totalOwedChargesAndTaxes);
                                 * try {
                                 * if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                 * postInterestOrPrincipalRepaymentTaxToJournal(
                                 * postedTaxChargeResultMap, loan,
                                 * roundBigDecimalAmount(totalInterestOwed),
                                 * INTEREST_REPAYMENT,
                                 * schedule, productResponseDto,
                                 * accessToken);
                                 * postInterestOrPrincipalChargesToJournal(
                                 * postedTaxChargeResultMap, loan,
                                 * productResponseDto,
                                 * roundBigDecimalAmount(totalInterestOwed),
                                 * INTEREST_REPAYMENT, schedule,
                                 * accessToken);
                                 *
                                 * TransactionJournalDto transactionJournalDto = TransactionJournalDto
                                 * .builder()
                                 * .requestId(UUID.randomUUID()
                                 * .toString())
                                 * .initiatedBy(loan
                                 * .getCreatedBy())
                                 * .approvedBy(loan.getReviewedBy())
                                 * .transactionCategory(
                                 * TRANSACTION_CATEGORY)
                                 * .loanContractId(loan.getLoanId()
                                 * .toString())
                                 * .transactionSource(
                                 * TRANSACTION_SOURCE)
                                 * .transactionSubSource(
                                 * TRANSACTION_SUBSOURCE)
                                 * .initiatedByBranchCode(loan
                                 * .getInitiatorBranch())
                                 * .approvedByBranchCode(loan
                                 * .getReviewerBranch())
                                 * .thirdPartySource(SYSTEM_NAME)
                                 * .currencyCode(loan
                                 * .getCurrency())
                                 * .approvedDate(getUTCDateTimeStamp())
                                 * .initiatedDate(getUTCDateTimeStamp())
                                 * .valueDate(getUTCDateTimeStamp())
                                 * .loanContractId(loan
                                 * .getLoanAccount())
                                 * .isFuture(false)
                                 * .isCrossCurrency(true)
                                 * .creditEntries(creditEntries)
                                 * .debitEntries(debitEntries)
                                 * .build();
                                 * loanDisbursementService
                                 * .postJournalEntry(
                                 * transactionJournalDto);
                                 *
                                 * }
                                 *
                                 * if (totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0) {
                                 * postInterestOrPrincipalRepaymentTaxToJournal(
                                 * postedTaxChargeResultMap, loan,
                                 * roundBigDecimalAmount(totalPrincipalOwed),
                                 * PRINCIPAL_REPAYMENT,
                                 * schedule, productResponseDto,
                                 * accessToken);
                                 * postInterestOrPrincipalChargesToJournal(
                                 * postedTaxChargeResultMap, loan,
                                 * productResponseDto,
                                 * roundBigDecimalAmount(totalPrincipalOwed),
                                 * PRINCIPAL_REPAYMENT, schedule,
                                 * accessToken);
                                 *
                                 * TransactionJournalDto transactionJournalDto = TransactionJournalDto
                                 * .builder()
                                 * .requestId(UUID.randomUUID()
                                 * .toString())
                                 * .initiatedBy(loan
                                 * .getCreatedBy())
                                 * .approvedBy(loan.getReviewedBy())
                                 * .transactionCategory(
                                 * TRANSACTION_CATEGORY)
                                 * .loanContractId(loan.getLoanId()
                                 * .toString())
                                 * .transactionSource(
                                 * TRANSACTION_SOURCE)
                                 * .transactionSubSource(
                                 * TRANSACTION_SUBSOURCE)
                                 * .initiatedByBranchCode(loan
                                 * .getInitiatorBranch())
                                 * .approvedByBranchCode(loan
                                 * .getReviewerBranch())
                                 * .thirdPartySource(SYSTEM_NAME)
                                 * .currencyCode(loan
                                 * .getCurrency())
                                 * .approvedDate(getUTCDateTimeStamp())
                                 * .initiatedDate(getUTCDateTimeStamp())
                                 * .valueDate(getUTCDateTimeStamp())
                                 * .loanContractId(loan
                                 * .getLoanAccount())
                                 * .isFuture(false)
                                 * .isCrossCurrency(true)
                                 * .creditEntries(creditEntries)
                                 * .debitEntries(debitEntries)
                                 * .build();
                                 * loanDisbursementService
                                 * .postJournalEntry(
                                 * transactionJournalDto);
                                 * }
                                 *
                                 * if (postedTaxChargeResultMap.get(POSTED_TAX_AMOUNT)
                                 * .compareTo(BigDecimal.ZERO) > 0) {
                                 * schedule.setTaxesPaid(postedTaxChargeResultMap
                                 * .get(POSTED_TAX_AMOUNT));
                                 *
                                 * }
                                 *
                                 * if (postedTaxChargeResultMap.get(POSTED_CHARGE_AMOUNT)
                                 * .compareTo(BigDecimal.ZERO) > 0) {
                                 * schedule.setFeesPaid(postedTaxChargeResultMap
                                 * .get(POSTED_CHARGE_AMOUNT));
                                 *
                                 * }
                                 *
                                 * eodStatus = EODStatusEnum.Successful.name();
                                 * eodMessage.append(String.
                                 * format("\nEodActivitiesService | paying taxes and charges for loan ID [ %s] | charge amount %.2f | tax amount %.2f"
                                 * , loan.getLoanAccount(),
                                 * postedTaxChargeResultMap.get(POSTED_CHARGE_AMOUNT),postedTaxChargeResultMap.
                                 * get(POSTED_TAX_AMOUNT)));
                                 *
                                 * } catch (Exception e) {
                                 * log.
                                 * error("EodActivitiesService | Error paying taxes and charges for loan ID ["
                                 * + loan.getLoanId() + "]", e);
                                 *
                                 * eodStatus = EODStatusEnum.Failed.name();
                                 * eodMessage.append(String.
                                 * format("\nEodActivitiesService | Error paying taxes and charges for loan ID [ %s] | %s"
                                 * , loan.getLoanAccount(),e.getMessage()));
                                 *
                                 * //throw e;
                                 * }
                                 * }
                                 */

                                // Start processing repayments

                                // Scenario 1. If total owed is less than customer's available balance
                                if (CommonUtil.bigDecimalFuzzyCompare(totalOwed, BigDecimal.ZERO, BigDecimal.valueOf(0.01)) > 0 && totalOwed.compareTo(customerAvailableBalance) <= 0) {

                                        log.info("EodActivitiesService | Attempting Full Repayment Total owed ["
                                                + totalOwed + "] Customer Available Balance + ["
                                                + customerAvailableBalance
                                                + "] for loan ID ["
                                                + loan.getLoanId() + "]");

                                        try {
                                                if (totalPenalty != null && totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
                                                        RepaymentTransactionProcessingResult penaltyPaymentResult = postPenaltyPaymentJournal(
                                                                loan, schedule, totalPenalty, productResponseDto, cobDate);


                                                        if (penaltyPaymentResult != null && penaltyPaymentResult.getJournalResponseStatus() != null &&
                                                                !penaltyPaymentResult.getJournalResponseStatus().is_posting_success()) {
                                                                throw new LoanRepaymentException(penaltyPaymentResult.getEodMessage() + " | request: " + objectMapper.writeValueAsString(penaltyPaymentResult.getTransactionJournal()) +
                                                                        ", response: " + penaltyPaymentResult.getJournalResponseStatus().getJournal_response_body());
                                                        }

                                                        repaymentResult.appendMessage(penaltyPaymentResult.getEodMessage() != null ? penaltyPaymentResult.getEodMessage() : "");
                                                        repaymentResult.setPenaltyRepaymentAmount(totalPenalty);
                                                        repaymentResult.setStatus(penaltyPaymentResult.getEodStatus());

                                                        schedule.setPenaltyPaid(schedule.getPenaltyPaid() != null ? schedule.getPenaltyPaid().add(totalPenalty) : totalPenalty);
                                                        schedule = loanRepaymentScheduleRepository.save(schedule);

                                                }

                                                if (totalRepaymentAmount != null && totalRepaymentAmount.compareTo(BigDecimal.ZERO) > 0) {

                                                        RepaymentTransactionProcessingResult result = null;

                                                        if (totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0 && totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                result = postPrincipalAndInterestPaymentJournal(
                                                                        loan, schedule, roundBigDecimalAmount(totalPrincipalOwed), roundBigDecimalAmount(totalInterestOwed), productResponseDto, cobDate, false);

                                                        } else if (CommonUtil.bigDecimalFuzzyCompare(totalPrincipalOwed, BigDecimal.ZERO, BigDecimal.valueOf(0.01)) > 0) {
                                                                result = postPrincipalPaymentJournal(
                                                                        loan, schedule, roundBigDecimalAmount(totalPrincipalOwed), productResponseDto, cobDate);

                                                        } else if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                result = postInterestPaymentJournal(
                                                                        loan, schedule, roundBigDecimalAmount(totalInterestOwed), productResponseDto, cobDate);
                                                        }


                                                        if (result != null && result.getJournalResponseStatus() != null && result.getJournalResponseStatus().is_posting_success()) {
                                                                repaymentResult.setStatus(result.getEodStatus());
                                                                repaymentResult.appendMessage(result.getEodMessage());
                                                                repaymentResult.setTotalRepaymentAmount(totalOwed);
                                                                repaymentResult.setPrincipalRepaymentAmount(totalPrincipalOwed);
                                                                repaymentResult.setInterestRepaymentAmount(totalInterestOwed);
                                                                repaymentResult.setFullPayment(true);

                                                                schedule.setInterestPaid(schedule.getInterestPaid() != null ? schedule.getInterestPaid().add(totalInterestOwed) : totalInterestOwed);
                                                                schedule.setTotalAmountPaid(schedule.getTotalAmountPaid() != null ? schedule.getTotalAmountPaid().add(totalOwed) : totalOwed);
                                                                schedule.setPrincipalPaid(schedule.getPrincipalPaid() != null ? schedule.getPrincipalPaid().add(totalPrincipalOwed) : totalPrincipalOwed);
                                                                schedule.setPaymentStatus(LoanRepaymentStatus.PAID);

                                                                loanRepaymentScheduleRepository.save(schedule);
                                                        }else{
                                                            assert result != null;
                                                            repaymentResult.setStatus(result.getEodStatus());
                                                            repaymentResult.appendMessage(result.getEodMessage());
                                                            log.error("EodActivitiesService | Process Repayment Failed journal posting for schedule id: {}", schedule.getId());
                                                        }
                                                }

                                        } catch (Exception e) {
                                                log.error("EodActivitiesService | Error processing full repayment interest for loan ID ["
                                                        + loan.getLoanAccount() + "]", e);

                                                // eodStatus = EODStatusEnum.Failed.name();
                                                eodErrorMessage.append(String.format(
                                                        "\nEodActivitiesService | Error processing full repayment for loan ID [ %s ] | %s",
                                                        loan.getLoanAccount(),
                                                        CommonUtil.getStackTraceAsString(e, 100)));

                                                throw new InternalErrorException(eodErrorMessage.toString(), e);
                                        }
                                        // Attempt partial payments
                                } else if (CommonUtil.bigDecimalFuzzyCompare(totalOwed, BigDecimal.ZERO, BigDecimal.valueOf(0.01)) > 0) {

                                        log.info("EodActivitiesService | Attempting partial payment Total owed ["
                                                + totalOwed + "] Payable amount + ["
                                                + customerAvailableBalance
                                                + "] for loan ID ["
                                                + loan.getLoanId() + "]");

                                        // Scenario 2: Partial payments processing


                                        try {
                                                BigDecimal penaltyPaid = BigDecimal.ZERO;

                                                if (totalPenalty != null && totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
                                                        RepaymentTransactionProcessingResult penaltyPaymentResult = null;

                                                        if (customerAvailableBalance.compareTo(totalPenalty) > 0) {
                                                                penaltyPaymentResult = postPenaltyPaymentJournal(
                                                                        loan, schedule, totalPenalty, productResponseDto, cobDate);
                                                                penaltyPaid = totalPenalty;
                                                        } else {
                                                                penaltyPaymentResult = postPenaltyPaymentJournal(
                                                                        loan, schedule, customerAvailableBalance, productResponseDto, cobDate);
                                                                penaltyPaid = customerAvailableBalance;
                                                        }

                                                        repaymentResult.appendMessage(penaltyPaymentResult.getEodMessage() != null ? penaltyPaymentResult.getEodMessage() : "");
                                                        repaymentResult.setPenaltyRepaymentAmount(penaltyPaid);

                                                        schedule.setPenaltyPaid(schedule.getPenaltyPaid() != null ? schedule.getPenaltyPaid().add(penaltyPaid) : penaltyPaid);
                                                        loanRepaymentScheduleRepository.save(schedule);

                                                }

                                                BigDecimal balanceAfterPenalty = customerAvailableBalance
                                                        .subtract(penaltyPaid);

                                                BigDecimal partialPrincipalPayment = balanceAfterPenalty
                                                        .subtract(totalInterestOwed);

                                                RepaymentTransactionProcessingResult result = null;

                                                BigDecimal interestPaid = BigDecimal.ZERO;
                                                BigDecimal principalPaid = BigDecimal.ZERO;

                                                if (CommonUtil.bigDecimalFuzzyCompare(balanceAfterPenalty, BigDecimal.ZERO, BigDecimal.valueOf(0.01)) > 0) {
                                                        //Only take principal and interest only where there is value owed > 0 for both otherwise only interest is required
                                                        if (balanceAfterPenalty.compareTo(totalInterestOwed) > 0
                                                                && totalInterestOwed.compareTo(BigDecimal.ZERO) > 0
                                                                && totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0
                                                                && partialPrincipalPayment.compareTo(BigDecimal.ZERO) > 0) {

                                                                interestPaid = totalInterestOwed;
                                                                principalPaid = partialPrincipalPayment;

                                                                result = postPrincipalAndInterestPaymentJournal(loan, schedule,
                                                                        roundBigDecimalAmount(partialPrincipalPayment), roundBigDecimalAmount(totalInterestOwed), productResponseDto, cobDate, true);
                                                                //If no interest due to be paid take principal portion that is available
                                                        } else if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {

                                                                interestPaid = balanceAfterPenalty;

                                                                result = postInterestPaymentJournal(
                                                                        loan, schedule, roundBigDecimalAmount(balanceAfterPenalty), productResponseDto, cobDate);


                                                                //Let's take what we can from interest
                                                        } else if (totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0 &&
                                                                partialPrincipalPayment.compareTo(BigDecimal.ZERO) > 0) {
                                                                principalPaid = balanceAfterPenalty;

                                                                result = postPrincipalPaymentJournal(
                                                                        loan, schedule, roundBigDecimalAmount(balanceAfterPenalty), productResponseDto, cobDate);
                                                        }

                                                        if (result != null && result.getJournalResponseStatus() != null) {
                                                                repaymentResult.setStatus(result.getEodStatus());
                                                                repaymentResult.appendMessage(result.getEodMessage());

                                                                repaymentResult.setTotalRepaymentAmount(customerAvailableBalance);
                                                                repaymentResult.setPrincipalRepaymentAmount(principalPaid);
                                                                repaymentResult.setInterestRepaymentAmount(interestPaid);

                                                                schedule.setInterestPaid(schedule.getInterestPaid() != null ? schedule.getInterestPaid().add(interestPaid) : interestPaid);
                                                                schedule.setTotalAmountPaid(schedule.getTotalAmountPaid() != null ? schedule.getTotalAmountPaid().add(customerAvailableBalance) : customerAvailableBalance);
                                                                schedule.setPrincipalPaid(schedule.getPrincipalPaid() != null ? schedule.getPrincipalPaid().add(principalPaid) : principalPaid);
                                                        }

                                                        //This means only penalty was taken
                                                } else if (penaltyPaid.compareTo(BigDecimal.ZERO) > 0) {
//                                                        schedule.setTotalAmountPaid(schedule.getTotalAmountPaid() != null ? schedule.getTotalAmountPaid().add(schedule.getPenaltyPaid()) : schedule.getPenaltyPaid());
                                                        schedule.setPenaltyPaid(penaltyPaid);

                                                }

//                                                if (CommonUtil.bigDecimalFuzzyCompare(schedule.getTotalAmountPaid(), totalOwed, BigDecimal.valueOf(0.01)) >= 0) {
//                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PAID);
//                                                        schedule.setDateFullyPaid(LocalDate.now());
//                                                } else {
//                                                        totalOwed = schedule.getTotalAmountPaid().subtract(totalOwed);
//                                                        placeLiensForLoanOutstanding(totalOwed.abs(), cobDate, loan, schedule);
//                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
//                                                }
                                                // Check if the schedule is fully paid based on both total amount and penalty

                                                if (CommonUtil.bigDecimalFuzzyCompare(handleNullPointer(schedule.getTotalAmountPaid()), schedule.getTotalAmount(), BigDecimal.valueOf(0.01)) >= 0
                                                        && CommonUtil.bigDecimalFuzzyCompare(handleNullPointer(schedule.getPenaltyPaid()), handleNullPointer(schedule.getPenalty()), BigDecimal.valueOf(0.01)) >= 0) {
                                                        // Both total amount and penalty are fully paid
                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PAID);
                                                        schedule.setDateFullyPaid(LocalDate.now());
                                                        log.info("Schedule {} marked as PAID - Total amount and penalty fully paid", schedule.getId());

                                                } else {
                                                        BigDecimal remainingTotal = schedule.getTotalAmount().subtract(handleNullPointer(schedule.getTotalAmountPaid()));
                                                        BigDecimal remainingPenalty = handleNullPointer(schedule.getPenalty()).subtract(handleNullPointer(schedule.getPenaltyPaid()));
                                                        BigDecimal totalOutstanding = remainingTotal.add(remainingPenalty);

                                                        // Only place lien if there's an outstanding amount greater than the tolerance
                                                        if (totalOutstanding.compareTo(BigDecimal.valueOf(0.01)) > 0) {
                                                                log.info("Schedule {} is partially paid - Placing lien for outstanding amount: {}",
                                                                        schedule.getId(), totalOutstanding);
                                                                placeLiensForLoanOutstanding(totalOutstanding.abs(), cobDate, loan, schedule);
                                                        }
                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
                                                }

//                                                else if (penaltyPaid.compareTo(BigDecimal.ZERO) > 0 ||
//                                                        interestPaid.compareTo(BigDecimal.ZERO) > 0 ||
//                                                        principalPaid.compareTo(BigDecimal.ZERO) > 0) {
//
//                                                        ////TODO: Set Lien for the outstanding amount here
//                                                        placeLiensForLoanOutstanding(totalOwed, cobDate, loan, schedule);
//
//                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
//                                                }

                                                loanRepaymentScheduleRepository.save(schedule);

                                        } catch (Exception e) {
                                                log.error("EodActivitiesService | Error paying paying partial principal and full interest for loan ID ["
                                                        + loan.getLoanAccount() + "]", e);

                                                // eodStatus = EODStatusEnum.Failed.name();
                                                eodErrorMessage.append(String.format(
                                                        "\nEodActivitiesService | Error paying partial principal and full interest for loan ID [ %s ] | %s",
                                                        loan.getLoanAccount(),
                                                        CommonUtil.getStackTraceAsString(e, 100)));

                                                throw new InternalErrorException(eodErrorMessage.toString(), e);
                                        }
                                        //Comment for now since we're having some data migration issues where schedule is out of sync with loan account
                                }/* else { //If nothing owed, set schedule to paid
                                        schedule.setPaymentStatus(LoanRepaymentStatus.PAID);

                                        loanRepaymentScheduleRepository.save(schedule);
                                }*/
                        }
                   } else {
                           OverPaymentScheduleModel overPaymentScheduleModel = OverPaymentScheduleModel.builder()
                                   .scheduleId(schedule.getId())
                                   .loanId(schedule.getLoanId())
                                   .totalAmount(totalAmount)
                                   .totalAmountPaid(totalPaid)
                                   .paymentStatus(schedule.getPaymentStatus())
                                   .createdAt(LocalDateTime.now())
                                   .build();
                           overPaymentScheduleRepository.save(overPaymentScheduleModel);
                           repaymentResult.setStatus(EODStatusEnum.Not_Processed);
                           repaymentResult.setTotalRepaymentAmount(schedule.getTotalAmount());
                           repaymentResult.appendMessage(String.format(
                                   "Total amount paid is greater or equal total amount| Total amount %s | Total amount paid %.2f",
                                   totalAmount, totalPaid));
                   }
                }
                return repaymentResult;
        }

        private BigDecimal handleNullPointer(BigDecimal value) {
                return value != null ? value : BigDecimal.ZERO;
        }

        private BigDecimal updateCustomerBalanceFromOtherSources(BigDecimal customerAvailableBalance, BigDecimal totalOwed, LoanModel loan, LoanRepaymentScheduleModel loanRepaymentScheduleModel, LocalDate cobDate) {

                try {
                        String token = CommonUtil.getCurrentUserToken();

                        BigDecimal balanceRequired = totalOwed.subtract(customerAvailableBalance);
                        final BigDecimal[] outstandingBalanceRequired = {balanceRequired.add(BigDecimal.ZERO)};

                        CustomerProfileResponseDto.CustomerProfileDto customerProfile = customerProfileRetrieverService.retrieveCustomerProfile("", loan.getCustomerId());

                        List<CustomerProductDto> customerProducts = customerProfile.getCustomer_products();

                        customerProducts.stream()
                                .map(CustomerProductDto::getAccountNumber)
                                .filter(accountNumber -> !accountNumber.equals(loan.getRepaymentAcct()))
                                .forEach(accountNumber -> {
                                        ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                                                .fetchAccountDetails(accountNumber, CommonUtil.prependBearerToAccessToken(token));

                                        if (accountDetails != null && accountDetails.getBody() != null && accountDetails.getBody().getValue() != null) {

                                                AccountRetrieverResponseDto.AccountValue account = accountDetails.getBody().getValue();

                                                if (account.getIsJointAccount() || Constants.CUSTODIAL_ACCOUNTS.equals(account.getAccountGroup())) {
                                                        return;
                                                }

                                                if(!Objects.equals(account.getCurrencyCode(), loan.getCurrency())){
                                                        log.info("Currency mismatch");
                                                        return;
                                                }

                                                BigDecimal accountBalance = account.getAvailableBalance()
                                                        .subtract(account.getMinBalance());


                                                if (accountBalance.compareTo(BigDecimal.ZERO) > 0 && outstandingBalanceRequired[0].compareTo(BigDecimal.ZERO) > 0) {

                                                        BigDecimal sweepFunds = accountBalance.compareTo(outstandingBalanceRequired[0]) > 0 ? outstandingBalanceRequired[0] : accountBalance;

                                                        DebitEntries debitEntry = DebitEntries.builder()
                                                                .debitAccountNumber(accountNumber)
                                                                .debitNarration(String.format("Set-off for Loan Repayment - Loan %s - Loan Schedule Ref %s - %s", loan.getProductName(), loan.getLoanAccount(), loanRepaymentScheduleModel.getId().toString()))
                                                                .debitAmount(sweepFunds)
                                                                .build();

                                                        CreditEntries creditEntry = CreditEntries.builder()
                                                                .creditAccountNumber(loan.getRepaymentAcct())
                                                                .creditNarration(String.format("Set-off for Loan Repayment - Loan %s - Loan Schedule Ref %s - %s", loan.getProductName(), loan.getLoanAccount(), loanRepaymentScheduleModel.getId().toString()))
                                                                .creditAmount(sweepFunds)
                                                                .build();

                                                        TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
                                                                .requestId(UUID.randomUUID().toString())
                                                                .initiatedBy(SYSTEM_NAME)
                                                                .approvedBy(SYSTEM_NAME)
                                                                .transactionCategory(TRANSACTION_CATEGORY)
                                                                .transactionSource(TRANSACTION_SOURCE)
                                                                .transactionSubSource(TRANSACTION_SUBSOURCE)
                                                                .initiatedByBranchCode(loan.getInitiatorBranch())
                                                                .approvedByBranchCode(loan.getReviewerBranch())
                                                                .thirdPartySource(SYSTEM_NAME)
                                                                .currencyCode(loan.getCurrency())
                                                                .approvedDate(getUTCDateTimeStampAt2AM())
                                                                .initiatedDate(getUTCDateTimeStampAt2AM())
                                                                .valueDate(String.valueOf(cobDate))
                                                                .loanContractId(loan.getLoanAccount())
                                                                .isFuture(false)
                                                                .isCrossCurrency(false)
                                                                .channelId(CHANNEL_ID)
                                                                .creditEntries(List.of(creditEntry))
                                                                .debitEntries(List.of(debitEntry))
                                                                .build();

                                                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);

                                                        log.info("EodActivitiesService | Eod Loan Repayment |Journal posting payload:{} "
                                                                ,transactionJournalDto);

                                                        if (response != null && response.is_posting_success()) {
                                                                outstandingBalanceRequired[0] = outstandingBalanceRequired[0].subtract(sweepFunds);
                                                        }
                                                }

                                        }

                                });

                        //Return new account balance after funds sweep
                        ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                                .fetchAccountDetails(loan.getRepaymentAcct(), CommonUtil.prependBearerToAccessToken(token));

                        AccountRetrieverResponseDto.AccountValue account = accountDetails.getBody().getValue();

                        customerAvailableBalance =  account.getAvailableBalance().subtract(account.getMinBalance());
                } catch (Exception ex) {
                        //TODO: Log exception
                        log.info("Error sweeping funds from customer's other accounts {}", ex.getMessage());

                }
                return customerAvailableBalance;

        }


        @SneakyThrows
        private void placeLiensForLoanOutstanding(BigDecimal outstandingAmount, LocalDate cobDate, LoanModel loan, LoanRepaymentScheduleModel schedule) {

                log.info("Inside placeLiensForLoanOutstanding | Lien amount :: {}", outstandingAmount);

                if(schedule.getLienId() == null) {

                        PlaceLienRequestDto placeLienRequestDto = PlaceLienRequestDto.builder()
                                .accountNo(loan.getRepaymentAcct())
                                .lienAmount(outstandingAmount)
                                .lienPurpose(String.format("Loan Repayment Recovery Lien for Loan %s on schedule %s", loan.getLoanAccount(), schedule.getId()))
                                .requestedBy(SYSTEM_NAME)
                                .transactionDate(String.valueOf(cobDate))
                                .branchCode(LIEN_BRANCH_CODE)
                                .build();

                        log.info("placeLiensForLoanOutstanding | Lien placement request dto :: " + objectMapper.writeValueAsString(placeLienRequestDto));


                        PlaceLienResponseDto placeLienResponseDto =  lienManagementService.placeLien(placeLienRequestDto, schedule);

                        log.info("placeLiensForLoanOutstanding | Lien placement response dto :: " + objectMapper.writeValueAsString(placeLienResponseDto));


                        if(placeLienResponseDto != null) {
                                if(placeLienResponseDto.isSuccess()) {
                                        schedule.setLienId(placeLienResponseDto.getValue().getActiveLienRequestId());
                                }
                        }
                }
        }


        private void removeLienBeforeRepayment(LoanRepaymentScheduleModel schedule, UserProfileDto userProfile) throws JsonProcessingException {

                if(schedule.getLienId() != null) {

                        RemoveLienRequestDto removeLienRequestDto = RemoveLienRequestDto.builder()
                                .activeLienRequestId(schedule.getLienId())
                                .branchCode(LIEN_BRANCH_CODE)
                                .deletedBy(SYSTEM_NAME)
                                .build();


                        RemoveLienResponseDto removeLienResponseDto =  lienManagementService.removeLien(removeLienRequestDto, schedule);

                        if(removeLienResponseDto != null) {
                                if(removeLienResponseDto.isSuccess()) {
                                        schedule.setLienId(null);
                                }
                        }
                }
        }


        /////////////////////////////////////////////////////////////////////////////////////////////////////////

        public EODLogDataDto initializeEODActivityLogging(EODRunTriggerDto eodRunTriggerDto,
                        int totalCount, String activityName) {

                EODLogDataDto eodLogDataDtoTemplate = new EODLogDataDto();

                eodLogDataDtoTemplate.setEocRunId(eodRunTriggerDto.getEocRunId());
                eodLogDataDtoTemplate.setEocRunName(eodRunTriggerDto.getEocRunName());
                eodLogDataDtoTemplate.setStageId(eodRunTriggerDto.getStageId());
                eodLogDataDtoTemplate.setStageName(eodRunTriggerDto.getStageName());
                eodLogDataDtoTemplate.setModule(eodRunTriggerDto.getModule());
                eodLogDataDtoTemplate.setImpactedDatabaseTables(List.of("lm_loan_repayment_schedule"));
                eodLogDataDtoTemplate.setBranchCode(eodRunTriggerDto.getBranchCode());
                eodLogDataDtoTemplate.setBranchName(eodRunTriggerDto.getBranchName());
                eodLogDataDtoTemplate.setTotalNumberOfStages(eodRunTriggerDto.getTotalNumberOfStages());
                eodLogDataDtoTemplate.setTotalNumberOfActivities(eodRunTriggerDto.getTotalNumberOfActivities());
                eodLogDataDtoTemplate.setLogLevel("Info");
                eodLogDataDtoTemplate.setTotalCount(totalCount);
                eodLogDataDtoTemplate.setSortCode(eodRunTriggerDto.getSortCode());

                eodLogDataDtoTemplate.setActivityId(eodRunTriggerDto.getActivityId());
                eodLogDataDtoTemplate.setActivityName(activityName);
                eodLogDataDtoTemplate.setCoreBankingDate(eodRunTriggerDto.getCoreBankingDate());
                eodLogDataDtoTemplate.setCobDate(eodRunTriggerDto.getCobDate());
                eodLogDataDtoTemplate.setRetry(eodRunTriggerDto.isRetry());

                // Log EOD session start
                EODLogDataDto eodLogDataDto = new EODLogDataDto();

                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                eodLogDataDto.setActivityStatus("Initiated");
                eodLogDataDto.setLogMessage(String.format("Initiated %s EOD Process", activityName));
                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                //If total count is zero then flag will return false
                logEODActivity(eodLogDataDto, totalCount == 0);

                return eodLogDataDtoTemplate;

        }

        public void logEODActivity(EODLogDataDto eodLogDataDto, boolean hasActivityRunEnded) {
                EODLogDto eodLogDto = new EODLogDto();

                try {
                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
                        eodLogDto.setLogData(List.of(eodLogDataDto));

                        eodActivityLoggingClient.logEODActivity(eodLogDto);

                        
                       // Run notification if Activity has ended 
                        if(hasActivityRunEnded){
                                eodLogDataDto.setTotalCount(1);
                                eodLogDataDto.setTotalSuccessful(1);
                                eodLogDataDto.setTotalFailed(0);
                                eodLogDataDto.setHasActivityRunEnded(true);
                                eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                eodLogDto.setLogData(List.of(eodLogDataDto));
                                eodLogDataDto.setLogMessage("No loan is due for repayment at this time");
                                eodActivityLoggingClient.logEODActivity(eodLogDto);

                                EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder()
                                        .ActivityRunId(eodLogDataDto.getEocRunId())
                                        .Status(true)
                                        .CurrentlyRunningEoCId(eodLogDataDto.getEocRunId())
                                        .CycleId(eodLogDataDto.getEocRunId())
                                        .BranchCode(eodLogDataDto.getBranchCode())
                                        .BranchName(eodLogDataDto.getBranchName())
                                        .build();
                                eoDActivityEndNotificationClient.logEODEndActivityNotification(eodEndNotificationDto);

                                // Send notification to Kafka
                                UpdateActivityRunStatusRequestDto updateActivityRunStatusRequestDto = new UpdateActivityRunStatusRequestDto();
                                updateActivityRunStatusRequestDto.setEocRunId(eodLogDataDto.getEocRunId());
                                updateActivityRunStatusRequestDto.setActivityId(eodLogDataDto.getActivityId());
                                updateActivityRunStatusRequestDto.setStatus(EODStatusEnum.Successful.name());
                                updateActivityRunStatusRequestDto.setTotalVolumesToBeProcessed(totalRepaymentCount);
                                updateActivityRunStatusRequestDto.setTotalVolumesProcessed(totalRepaymentProcessedCount);
                                updateActivityRunStatusRequestDto.setTotalVolumesFailed(totalRepaymentFailedCount);
                                updateActivityRunStatusRequestDto.setTotalVolumesSkipped(totalRepaymentSkippedCount);
                                updateActivityRunStatusRequestDto.setTotalVolumePassed(totalRepaymentSuccessCount);

                                kafkaProducer.sendMessage(updateActivityRunStatusRequestDto.toString(), EOC_KAFKA_TOPIC);
                                
                        }

                        log.info("logging EOC repayment activity {}", eodLogDto.toString());

                } catch (Exception ex) {
                        log.info("Error logging EOC repayment activity {}", ex.getMessage());
                }

        }

        private RepaymentTransactionProcessingResult postPenaltyPaymentJournal(LoanModel loan, LoanRepaymentScheduleModel loanRepaymentSchedule, BigDecimal penalty, ProductResponseDto productResponseDto, LocalDate cobDate) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                EODStatusEnum eodStatus = null;
                String eodMessage = null;
                JournalResponseStatus response = null;
                TransactionJournalDto transactionJournalDto = null;

                try {
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntries(),
                                        AccountEventEnum.PenaltyRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (StringUtils.isBlank(ledger.getAccountNumber())) {
                                        throw new InternalErrorException(String.format(
                                                        "Penalty Repayment Ledger for loan :%s on loan product: %s is missing",
                                                        loan.getLoanAccount(),
                                                        productResponseDto.getResponseData().getName()));
                                }

                                if (ledger.getType().equalsIgnoreCase("Credit")) {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration(String.format("Penalty Repayment - Loan %s - Loan Ref %s - %s", loan.getProductName(), loan.getLoanAccount(), loanRepaymentSchedule.getId().toString()))
                                                        .creditAmount(penalty)
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        if (StringUtils.isBlank(loan.getRepaymentAcct())) {
                                throw new InternalErrorException(String.format(
                                                "Customer repayment/settlement account Repayment Ledger for loan :%s is empty",
                                                loan.getLoanAccount()));
                        }

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration(String.format("Penalty Repayment - Loan %s - Loan Ref %s - %s", loan.getProductName(), loan.getLoanAccount(), loanRepaymentSchedule.getId().toString()))
                                        .debitAmount(penalty)
                                        .build();

                        transactionJournalDto = TransactionJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                        .approvedByBranchCode(loan.getReviewerBranch())
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(loan.getCurrency())
                                        .approvedDate(getUTCDateTimeStampAt2AM())
                                        .initiatedDate(getUTCDateTimeStampAt2AM())
                                        .valueDate(String.valueOf(cobDate))
                                        .loanContractId(loan.getLoanAccount())
                                        .isFuture(false)
                                        .isCrossCurrency(false)
                                        .channelId(CHANNEL_ID)
                                        .creditEntries(creditEntries)
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        response = loanDisbursementService
                                        .postJournalEntry(transactionJournalDto);
                        log.info("EodActivitiesService | Penalty accrual journal posted | ", response);

                        log.info("EodActivitiesService | Eod Loan Repayment |Journal posting payload:{} "
                                ,objectMapper.writeValueAsString(transactionJournalDto));

                        eodStatus = EODStatusEnum.Successful;
                        eodMessage = "Penalty repayment success for [" + loan.getLoanAccount() + "]";

                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " on loan product: " + productResponseDto.getResponseData().getName(), e);
                        eodStatus = EODStatusEnum.Failed;

                        eodMessage = "Penalty repayment failed for [" + loan.getLoanAccount() + "] FAILED | on loan product: " + productResponseDto.getResponseData().getName() + ", "
                                        + CommonUtil.getStackTraceAsString(e, 4);

//                        throw new LoanRepaymentException(eodMessage);

                        return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, response, transactionJournalDto);


                }

                return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, response, transactionJournalDto);
        }

        private RepaymentTransactionProcessingResult postInterestPaymentJournal(LoanModel loan,
                                                                                LoanRepaymentScheduleModel loanRepaymentSchedule, BigDecimal amountPaid,
                                                                                ProductResponseDto productResponseDto, LocalDate cobDate) {

                log.info("EodActivitiesService | Processing interest payment for Approver branch [{}]",
                                loan.getReviewerBranch());

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                EODStatusEnum eodStatus = null;
                String eodMessage = null;
                JournalResponseStatus journalResponseStatus = null;
                TransactionJournalDto transactionJournalDto = null;

                try {

                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntries(),
                                        AccountEventEnum.InterestRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Credit")) {
                                        if (StringUtils.isBlank(ledger.getAccountNumber())) {
                                                throw new InternalErrorException(String.format(
                                                                "Interest Repayment Ledger for loan :%s on loan product: %s is missing",
                                                                loan.getLoanAccount(),
                                                                productResponseDto.getResponseData().getName()));
                                        }

                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration(String.format("Interest Payment - Loan %s - Loan Ref %s - %s", loan.getProductName(), loan.getLoanAccount(), loanRepaymentSchedule.getId().toString()))
                                                        .creditAmount(amountPaid)
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }

                        });

                        if (StringUtils.isBlank(loan.getRepaymentAcct())) {
                                throw new InternalErrorException(String.format(
                                                "Customer repayment/settlement account Repayment Ledger for loan :%s is empty",
                                                loan.getLoanAccount()));
                        }

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration(String.format("Interest Payment - Loan %s - Loan Ref %s - %s", loan.getProductName(), loan.getLoanAccount(), loanRepaymentSchedule.getId().toString()))
                                        .debitAmount(amountPaid)
                                        .build();

                        transactionJournalDto = TransactionJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .loanContractId(loan.getLoanId().toString())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                        .approvedByBranchCode(loan.getReviewerBranch())
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(loan.getCurrency())
                                        .approvedDate(getUTCDateTimeStampAt2AM())
                                        .initiatedDate(getUTCDateTimeStampAt2AM())
                                        .valueDate(String.valueOf(cobDate))
                                        .loanContractId(loan.getLoanAccount())
                                        .isFuture(false)
                                        .isCrossCurrency(false)
                                        .channelId(CHANNEL_ID)
                                        .creditEntries(creditEntries)
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        journalResponseStatus = loanDisbursementService
                                        .postJournalEntry(transactionJournalDto);

                        eodStatus = EODStatusEnum.Successful;
                        eodMessage = "\nInterest repayment success for [" + loan.getLoanAccount() + "]";

                        log.info("EodActivitiesService | Interest payment journal posted | {}",
                                        journalResponseStatus.getJournal_response_body());

                        log.info("EodActivitiesService | Eod Loan Repayment |Journal posting payload:{} "
                                ,transactionJournalDto);
                } catch (Exception e) {
                        eodMessage = "Interest repayment failed for [" + loan.getLoanAccount() + "] on loan product: " + productResponseDto.getResponseData().getName() +  ", "
                                        + CommonUtil.getStackTraceAsString(e, 4);

                        log.error("EodActivitiesService | Error processing interest payment | " + amountPaid + " on loan product: " + productResponseDto.getResponseData().getName(), e);
                        eodStatus = EODStatusEnum.Failed;
                        return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, journalResponseStatus, transactionJournalDto);

//                        throw new LoanRepaymentException(eodMessage);
                }

                return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, journalResponseStatus, transactionJournalDto);
        }

        private RepaymentTransactionProcessingResult postPrincipalPaymentJournal(LoanModel loan, LoanRepaymentScheduleModel loanRepaymentSchedule,
                                                                                 BigDecimal principalAmount, ProductResponseDto productResponseDto, LocalDate cobDate) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                EODStatusEnum eodStatus = null;
                String eodMessage = null;
                JournalResponseStatus journalResponseStatus = null;
                TransactionJournalDto transactionJournalDto = null;

                try {



                        CreditEntries creditEntry = CreditEntries.builder()
                                        .creditAccountNumber(loan.getLoanAccount())
                                        .creditNarration(String.format("Principal Payment - Loan %s - Loan Ref %s - %s", loan.getProductName(), loan.getLoanAccount(), loanRepaymentSchedule.getId()))
                                        .creditAmount(principalAmount)
                                        .build();

                        creditEntries.add(creditEntry);


                        if (StringUtils.isBlank(loan.getRepaymentAcct())) {
                                throw new InternalErrorException(String.format(
                                                "Customer repayment/settlement account Repayment Ledger for loan :%s is empty",
                                                loan.getLoanAccount()));
                        }

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration(String.format("Principal Payment - Loan %s - Loan Ref %s -%s",loan.getProductName(), loan.getLoanAccount(), loanRepaymentSchedule.getId()))
                                        .debitAmount(principalAmount)
                                        .build();

                        transactionJournalDto = TransactionJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                        .approvedByBranchCode(loan.getReviewerBranch())
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(loan.getCurrency())
                                        .approvedDate(getUTCDateTimeStampAt2AM())
                                        .initiatedDate(getUTCDateTimeStampAt2AM())
                                        .valueDate(String.valueOf(cobDate))
                                        .loanContractId(loan.getLoanAccount())
                                        .isFuture(false)
                                        .isCrossCurrency(false)
                                        .channelId(CHANNEL_ID)
                                        .creditEntries(creditEntries)
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        journalResponseStatus = loanDisbursementService
                                        .postJournalEntry(transactionJournalDto);

                        eodStatus = EODStatusEnum.Successful;
                        eodMessage = "\nPrincipal Repayment success for [" + loan.getLoanAccount() + "]";

                        log.info("EodActivitiesService | Principal payment journal posted | {}",
                                        journalResponseStatus.getJournal_response_body());

                        log.info("EodActivitiesService | Eod Loan Repayment |Journal posting payload:{} "
                                ,transactionJournalDto);
                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing principal payment | "
                                        + principalAmount + " on loan product: " + productResponseDto.getResponseData().getName(), e);

                        eodMessage = "Principal repayment failed for [" + loan.getLoanAccount() + "] on loan product: " + productResponseDto.getResponseData().getName() +  ", "
                                        + CommonUtil.getStackTraceAsString(e, 4);
                        eodStatus = EODStatusEnum.Failed;
                        return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, journalResponseStatus, transactionJournalDto);

//                        throw new LoanRepaymentException(eodMessage);
                }

                return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, journalResponseStatus, transactionJournalDto);
        }

        private RepaymentTransactionProcessingResult postPrincipalAndInterestPaymentJournal(LoanModel loan,
                                                                                            LoanRepaymentScheduleModel loanRepaymentSchedule, BigDecimal principalAmount, BigDecimal interestAmount, ProductResponseDto productResponseDto, LocalDate cobDate, boolean isPartialPayment) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                EODStatusEnum eodStatus = null;
                String eodMessage = null;
                JournalResponseStatus journalResponseStatus = null;
                TransactionJournalDto transactionJournalDto = null;

                try {



                        CreditEntries creditEntry = CreditEntries.builder()
                                .creditAccountNumber(loan.getLoanAccount())
                                .creditNarration((isPartialPayment ? "Partial " : "") + String.format("Principal Payment - Loan %s - Loan Ref %s - %s",loan.getProductName(), loan.getLoanAccount(), loanRepaymentSchedule.getId().toString()))
                                .creditAmount(principalAmount)
                                .build();

                        creditEntries.add(creditEntry);


                        Optional<AccountingEntryDto> interestAccountingEntry = CommonUtil
                                .findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntries(),
                                        AccountEventEnum.InterestRepayment);

                        interestAccountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Credit")) {
                                        if (StringUtils.isBlank(ledger.getAccountNumber())) {
                                                throw new InternalErrorException(String.format(
                                                        "Interest Repayment Ledger for loan :%s on loan product: %s is missing",
                                                        loan.getLoanAccount(),
                                                        productResponseDto.getResponseData().getName()));
                                        }

                                        if(interestAmount.compareTo(BigDecimal.ZERO) > 0) {
                                                CreditEntries interestCreditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration(String.format("Interest Payment - Loan %s - Loan Ref %s - %s", loan.getProductName(), loan.getLoanAccount(), loanRepaymentSchedule.getId().toString()))
                                                        .creditAmount(interestAmount)
                                                        .build();

                                                creditEntries.add(interestCreditEntry);
                                        }
                                }

                        });



                        if (StringUtils.isBlank(loan.getRepaymentAcct())) {
                                throw new InternalErrorException(String.format(
                                        "Customer repayment/settlement account Repayment Ledger for loan :%s is empty",
                                        loan.getLoanAccount()));
                        }

                        DebitEntries debitEntries = DebitEntries.builder()
                                .debitAccountNumber(loan.getRepaymentAcct())
                                .debitNarration((isPartialPayment ? "Partial " : "") + String.format("Principal and Interest Payment - Loan %s - Loan Ref %s - %s",loan.getProductName(), loan.getLoanAccount(), loanRepaymentSchedule.getId().toString()))
                                .debitAmount(principalAmount.add(interestAmount))
                                .build();

                        transactionJournalDto = TransactionJournalDto.builder()
                                .requestId(UUID.randomUUID().toString())
                                .initiatedBy(SYSTEM_NAME)
                                .approvedBy(SYSTEM_NAME)
                                .transactionCategory(TRANSACTION_CATEGORY)
                                .transactionSource(TRANSACTION_SOURCE)
                                .transactionSubSource(TRANSACTION_SUBSOURCE)
                                .initiatedByBranchCode(loan.getInitiatorBranch())
                                .approvedByBranchCode(loan.getReviewerBranch())
                                .thirdPartySource(SYSTEM_NAME)
                                .currencyCode(loan.getCurrency())
                                .approvedDate(getUTCDateTimeStampAt2AM())
                                .initiatedDate(getUTCDateTimeStampAt2AM())
                                .valueDate(String.valueOf(cobDate))
                                .loanContractId(loan.getLoanAccount())
                                .isFuture(false)
                                .isCrossCurrency(false)
                                .channelId(CHANNEL_ID)
                                .creditEntries(creditEntries)
                                .debitEntries(List.of(debitEntries))
                                .build();

                        journalResponseStatus = loanDisbursementService
                                .postJournalEntry(transactionJournalDto);

                        eodStatus = EODStatusEnum.Successful;
                        eodMessage = "\n" + (isPartialPayment ? "Partial " : "")  +  "Principal and Interest Repayment success for [" + loan.getLoanAccount() + "] ";

                        log.info("EodActivitiesService | Principal and Interest payment journal posted | {}" + (isPartialPayment ? " - Partial" : ""),
                                journalResponseStatus.getJournal_response_body());

                        log.info("EodActivitiesService | Eod Loan Repayment |Journal posting payload:{} "
                                ,transactionJournalDto);
                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing principal payment | "
                                + principalAmount + " on loan product: " + productResponseDto.getResponseData().getName(), e);

                        eodMessage = (isPartialPayment ? "Partial " : "") + "Principal and Interest repayment failed for [" + loan.getLoanAccount() + "] on loan product: " + productResponseDto.getResponseData().getName() +  ", "
                                + CommonUtil.getStackTraceAsString(e, 4);
                        eodStatus = EODStatusEnum.Failed;

                        return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, journalResponseStatus, transactionJournalDto);

//                        throw new LoanRepaymentException(eodMessage);
                }

                return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, journalResponseStatus, transactionJournalDto);
        }


        public Map<String, BigDecimal> postInterestOrPrincipalChargesToJournal(
                        Map<String, BigDecimal> postedTaxChargeResultMap,
                        final LoanModel loan, final ProductResponseDto productResponseDto, BigDecimal amount,
                        String eventName, final LoanRepaymentScheduleModel scheduleModel, final String accessToken) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
                        ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto
                                        .getResponseData()
                                        .getChargeAndTaxResponse();
                        if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                                                .filter((entry) -> entry.getApplicableType()
                                                                .equals(ChargeAndTaxApplicableType.Charges)
                                                                && entry.getEvent().equalsIgnoreCase(eventName))
                                                .forEach((charge) -> {
                                                        ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever
                                                                        .retrieveChargeDetails(
                                                                                        charge.getEventId(),
                                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                                        accessToken));
                                                        BigDecimal totalPayableCharge = loanDisbursementService
                                                                        .calculateTotalPayableChargesOnLoan(
                                                                                        chargeResponseBodyDto.getData()
                                                                                                        .getCharge_value(),
                                                                                        amount);

                                                        postedTaxChargeResultMap.put(POSTED_CHARGE_AMOUNT,
                                                                        postedTaxChargeResultMap.getOrDefault(
                                                                                        POSTED_CHARGE_AMOUNT,
                                                                                        BigDecimal.ZERO)
                                                                                        .add(totalPayableCharge));

                                                        // If charge is > 0 then create a journal for the charge
                                                        ChargeResponseBodyDto.ResponseData.ChargeImpactedLedger revenueLedger = findAccountLedgerByLedgerType(
                                                                        chargeResponseBodyDto.getData()
                                                                                        .getCharge_impacted_ledgers());
                                                        if (revenueLedger != null
                                                                        && revenueLedger.getLedger_code() != null
                                                                        && totalPayableCharge.compareTo(
                                                                                        BigDecimal.ZERO) > 0) {
                                                                String revenueLedgerCode = revenueLedger
                                                                                .getLedger_code();
                                                                String currency = chargeResponseBodyDto.getData()
                                                                                .getCurrency();
                                                                String feeNarration = "- Management Fee - ";
                                                                if (eventName.equals(AccountEventEnum.PenaltyRepayment
                                                                                .name()) ||
                                                                                eventName.equals(
                                                                                                AccountEventEnum.PenaltyAccrual
                                                                                                                .name())) {
                                                                        feeNarration = "- Penalty Fee - ";
                                                                }

                                                                if (StringUtils.isBlank(revenueLedgerCode)) {
                                                                        throw new InternalErrorException(String.format(
                                                                                        "Charge revenue Ledger on Charge: %s for Loan: %s is missing",
                                                                                        charge.getChargeName(),
                                                                                        loan.getLoanAccount()));
                                                                }

                                                                TransactionJournalDto.CreditEntries chargeCreditEntry = TransactionJournalDto.CreditEntries
                                                                                .builder()
                                                                                .creditAmount(totalPayableCharge)
                                                                                .creditNarration(eventName + " - "
                                                                                                + feeNarration
                                                                                                + charge.getChargeName()
                                                                                                + " - Loan Ref "
                                                                                                + loan.getLoanAccount())
                                                                                .creditAccountNumber(revenueLedgerCode)
                                                                                .build();

                                                                // create debit entry - that will later be posted to the
                                                                // journal

                                                                if (StringUtils.isBlank(loan.getRepaymentAcct())) {
                                                                        throw new InternalErrorException(String.format(
                                                                                        "Customer repayment/settlement account Repayment Ledger for loan :%s is empty",
                                                                                        loan.getLoanAccount()));
                                                                }

                                                                TransactionJournalDto.DebitEntries chargeDebitEntry = TransactionJournalDto.DebitEntries
                                                                                .builder()
                                                                                .debitAmount(totalPayableCharge)
                                                                                .debitNarration(eventName + feeNarration
                                                                                                + charge.getChargeName()
                                                                                                + " - Loan Ref "
                                                                                                + loan.getLoanAccount())
                                                                                .debitAccountNumber(
                                                                                                loan.getDisburseAcct())
                                                                                .build();

                                                                creditEntries.add(chargeCreditEntry);
                                                                debitEntries.add(chargeDebitEntry);

                                                                // if this charge is subject to tax, then calculate the
                                                                // tax amount and create a
                                                                // journal for each of the applicable tax.
                                                                chargeResponseBodyDto.getData()
                                                                                .getCharge_applicable_taxes().stream()
                                                                                .forEach((applicableTax) -> {

                                                                                        TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever
                                                                                                        .retrieveTaxDetails(
                                                                                                                        applicableTax.getTax_id(),
                                                                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                                                                        accessToken));
                                                                                        BigDecimal totalPayableTax = loanDisbursementService
                                                                                                        .calculateTotalPayableTaxChargeOnLoan(
                                                                                                                        taxResponseBodyDto
                                                                                                                                        .getData()
                                                                                                                                        .getTax_values(),

                                                                                                                        totalPayableCharge);
                                                                                        postedTaxChargeResultMap.put(
                                                                                                        POSTED_TAX_AMOUNT,
                                                                                                        postedTaxChargeResultMap
                                                                                                                        .getOrDefault(POSTED_TAX_AMOUNT,
                                                                                                                                        BigDecimal.ZERO)
                                                                                                                        .add(totalPayableTax));

                                                                                        if (totalPayableTax
                                                                                                        .intValue() > 0) {
                                                                                                TransactionJournalDto.CreditEntries taxCreditEntry = TransactionJournalDto.CreditEntries
                                                                                                                .builder()
                                                                                                                .creditAmount(totalPayableTax)
                                                                                                                .creditNarration(
                                                                                                                                eventName + " - "
                                                                                                                                                + applicableTax.getTax_name()
                                                                                                                                                + " applicable to "
                                                                                                                                                + charge.getChargeName()
                                                                                                                                                + " - Loan Ref "
                                                                                                                                                + loan.getLoanAccount())
                                                                                                                .creditAccountNumber(
                                                                                                                                taxResponseBodyDto
                                                                                                                                                .getData()
                                                                                                                                                .getTax_impacted_ledgers()
                                                                                                                                                .get(0)
                                                                                                                                                .getLedger_code())
                                                                                                                .build();

                                                                                                TransactionJournalDto.DebitEntries taxDebitEntry = TransactionJournalDto.DebitEntries
                                                                                                                .builder()
                                                                                                                .debitAmount(totalPayableTax)
                                                                                                                .debitNarration(eventName
                                                                                                                                + " - "
                                                                                                                                + applicableTax.getTax_name()
                                                                                                                                + " applicable to "
                                                                                                                                + charge.getChargeName()
                                                                                                                                + " - Loan Ref "
                                                                                                                                + loan.getLoanAccount())
                                                                                                                .debitAccountNumber(
                                                                                                                                loan.getDisburseAcct())
                                                                                                                .build();

                                                                                                creditEntries.add(
                                                                                                                taxCreditEntry);
                                                                                                debitEntries.add(
                                                                                                                taxDebitEntry);
                                                                                        }
                                                                                });
                                                        }
                                                });
                        }
                }
                return postedTaxChargeResultMap;
        }

        public Map<String, BigDecimal> postInterestOrPrincipalRepaymentTaxToJournal(
                        Map<String, BigDecimal> postedTaxChargeResultMap, LoanModel loan, final BigDecimal amount,
                        String eventName,
                        LoanRepaymentScheduleModel scheduleModel, final ProductResponseDto productResponseDto,
                        final String accessToken) {

                if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
                        ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto
                                        .getResponseData()
                                        .getChargeAndTaxResponse();
                        if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                                // for interest repayment
                                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                                                .filter((entry) -> entry.getApplicableType()
                                                                .equals(ChargeAndTaxApplicableType.Taxes)
                                                                && entry.getEvent().equalsIgnoreCase(eventName))
                                                .forEach((tax) -> {
                                                        TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever
                                                                        .retrieveTaxDetails(
                                                                                        tax.getEventId(),
                                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                                        accessToken));
                                                        BigDecimal taxAmt = loanDisbursementService
                                                                        .calculateTotalPayableTaxChargeOnLoan(
                                                                                        taxResponseBodyDto.getData()
                                                                                                        .getTax_values(),
                                                                                        amount);
                                                        postedTaxChargeResultMap.put(POSTED_TAX_AMOUNT,
                                                                        postedTaxChargeResultMap.getOrDefault(
                                                                                        POSTED_TAX_AMOUNT,
                                                                                        BigDecimal.ZERO)
                                                                                        .add(taxAmt));

                                                        // If totalPayableTax is > 0 then create a journal
                                                        if (taxAmt.intValue() > 0) {
                                                                String currency = taxResponseBodyDto.getData()
                                                                                .getCurrency();

                                                                if (taxResponseBodyDto.getData()
                                                                                .getTax_impacted_ledgers().isEmpty()) {
                                                                        throw new InternalErrorException(String.format(
                                                                                        "Tax Liability Ledgers on Charge: %s for Loan: %s is missing",
                                                                                        tax.getChargeName(),
                                                                                        loan.getLoanAccount()));
                                                                }

                                                                TransactionJournalDto.CreditEntries taxCreditEntry = TransactionJournalDto.CreditEntries
                                                                                .builder()
                                                                                .creditAmount(taxAmt)
                                                                                .creditNarration(eventName + " - "
                                                                                                + tax.getChargeName()
                                                                                                + " - Loan "
                                                                                                + loan.getProductName()
                                                                                                + " - Loan Ref "
                                                                                                + loan.getLoanAccount())
                                                                                .creditAccountNumber(taxResponseBodyDto
                                                                                                .getData()
                                                                                                .getTax_impacted_ledgers()
                                                                                                .get(0)
                                                                                                .getLedger_code())
                                                                                .build();

                                                                if (StringUtils.isBlank(loan.getRepaymentAcct())) {
                                                                        throw new InternalErrorException(String.format(
                                                                                        "Customer repayment/settlement account Repayment Ledger for loan :%s is empty",
                                                                                        loan.getLoanAccount()));
                                                                }

                                                                TransactionJournalDto.DebitEntries taxDebitEntry = TransactionJournalDto.DebitEntries
                                                                                .builder()
                                                                                .debitAmount(taxAmt)
                                                                                .debitNarration(eventName + " - "
                                                                                                + tax.getChargeName()
                                                                                                + " - Loan "
                                                                                                + loan.getProductName()
                                                                                                + " - Loan Ref "
                                                                                                + loan.getLoanAccount())
                                                                                .debitAccountNumber(
                                                                                                loan.getRepaymentAcct())
                                                                                .build();

                                                                TransactionJournalDto transactionJournalDto = TransactionJournalDto
                                                                                .builder()
                                                                                .requestId(UUID.randomUUID().toString())
                                                                                .initiatedBy(scheduleModel
                                                                                                .getCreatedBy())
                                                                                .approvedBy(loan.getReviewedBy())
                                                                                .transactionCategory(
                                                                                        TRANSACTION_CATEGORY)
                                                                                .loanContractId(loan.getLoanId()
                                                                                                .toString())
                                                                                .transactionSource(TRANSACTION_SOURCE)
                                                                                .transactionSubSource(
                                                                                                TRANSACTION_SUBSOURCE)
                                                                                .initiatedByBranchCode(loan
                                                                                                .getInitiatorBranch())
                                                                                .approvedByBranchCode(loan
                                                                                                .getReviewerBranch())
                                                                                .thirdPartySource(SYSTEM_NAME)
                                                                                .currencyCode(currency)
                                                                                .approvedDate(getUTCDateTimeStampAt2AM())
                                                                                .initiatedDate(getUTCDateTimeStampAt2AM())
                                                                                .valueDate(getUTCDateTimeStamp())
                                                                                .loanContractId(loan.getLoanAccount())
                                                                                .isFuture(false)
                                                                                .isCrossCurrency(false)
                                                                                .channelId(CHANNEL_ID)
                                                                                .creditEntries(List.of(taxCreditEntry))
                                                                                .debitEntries(List.of(taxDebitEntry))
                                                                                .build();
                                                                loanDisbursementService
                                                                                .postJournalEntry(
                                                                                                transactionJournalDto);
                                                        }
                                                });
                        }
                }
                return postedTaxChargeResultMap;
        }

}
