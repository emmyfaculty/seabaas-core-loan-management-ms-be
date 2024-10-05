package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.request.EODEndNotificationDto;
import static com.bazaratech.seabaas.util.CommonUtil.*;
import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import com.bazaratech.seabaas.enums.EODStatusEnum;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.LoanRepaymentException;
import com.bazaratech.seabaas.services.model.RepaymentProcessingResult;
import com.bazaratech.seabaas.services.model.RepaymentTransactionProcessingResult;
import org.apache.commons.lang.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.account.management.AccountUpdateRequestDto;
import com.bazaratech.seabaas.client.account.management.AccountUpdateResponseDto;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.eod.EndofCycleNotification.EODActivityEndNotificationClient;
import com.bazaratech.seabaas.client.eod.ActivityLogging.EODActivityLoggingClient;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.request.UpdateActivityRunStatusRequestDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.request.EODLogDataDto;
import com.bazaratech.seabaas.dto.request.EODLogDto;
import com.bazaratech.seabaas.dto.request.EODRepaymentLogObjectDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.response.ChargeResponseBodyDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.dto.response.ProductChargeAndTaxResponseBodyDto;
import com.bazaratech.seabaas.dto.response.TaxResponseBodyDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.ChargeAndTaxApplicableType;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.model.EODRepaymentRecordModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.EODRepaymentRecordRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class EODLoanRepaymentService {
        private final Logger log = LoggerFactory.getLogger(this.getClass());
        private final EODRepaymentRecordRepository eodRecordRepository;
        private final LoanRepository loanRepository;
        private final LoanDisbursementService loanDisbursementService;
        private final RetrieveProductCreditFactoryDetails productDetails;
        private final AccountRetrieverClient accountRetrieverClient;
        private final AccountManagementClient accountManagementClient;
        private final EODActivityLoggingClient eodActivityLoggingClient;
        private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
        private final EODActivityEndNotificationClient eoDActivityEndNotificationClient;
        private final TaxDetailRetriever taxDetailRetriever;
        private final ChargeDetailRetriever chargeDetailsRetriever;
        private final ObjectMapper objectMapper;
        private final KafkaProducerService kafkaProducer;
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
                                       ObjectMapper objectMapper,EODActivityEndNotificationClient eoDActivityEndNotificationClient,
                                       LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                                       TaxDetailRetriever taxDetailRetriever, ChargeDetailRetriever chargeDetailsRetriever, KafkaProducerService kafkaProducer) {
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
                this.kafkaProducer = kafkaProducer;
        }

        public void processEODForDueRepayments(List<LoanRepaymentScheduleModel> dueLoanRepayments,
                                               EODRunTriggerDto eodRunTriggerDto, Map<UUID, ProductResponseDto> inMemoryProductCache) {
                try {

                        String token = getCurrentUserToken();

                        EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto,
                                        dueLoanRepayments.size(), EOD_LOAN_REPAYMENTS);

                        totalRepaymentCount = dueLoanRepayments.size();

                        log.info("EodActivitiesService | LOANS DUE FOR REPAYMENT | COUNT [{}]",
                                        dueLoanRepayments.size());

                        final int[] count = {0};

                        List<CompletableFuture<Void>> futures = new ArrayList<>();

                        Map<UUID, List<LoanRepaymentScheduleModel>> dueLoanRepaymentsByLoanId = dueLoanRepayments
                                        .stream()
                                        .collect(Collectors.groupingBy(LoanRepaymentScheduleModel::getLoanId));

                        // Process by loan id to prevent concurrent modification on the same loan
                        for (Map.Entry<UUID, List<LoanRepaymentScheduleModel>> entry : dueLoanRepaymentsByLoanId
                                        .entrySet()) {
                                CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {

                                        UUID loanId = entry.getKey();

                                        List<LoanRepaymentScheduleModel> dueLoanRepaymentForLoanId = entry.getValue();

                                        for (LoanRepaymentScheduleModel dueLoanRepayment : dueLoanRepaymentForLoanId) {

                                                boolean executorIsLast = dueLoanRepayments.size() - (count[0] + 1) == 0;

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
                                                                dueLoanRepayment, token, accountDetails, inMemoryProductCache);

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
                                                        eodRepaymentRecord.setAmount(dueLoanRepayment.getTotalAmount());
                                                        eodRepaymentRecord.setStatus(repaymentResult.getStatus().name());
                                                        eodRepaymentRecord.setDescription(repaymentResult.getMessage());
                                                        eodRecordRepository.save(eodRepaymentRecord);

                                                        eodLogDataDto.setActivityStatus(repaymentResult.getStatus().name());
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

        private RepaymentProcessingResult processRepayment(LoanRepaymentScheduleModel schedule, String accessToken,
                                                           ResponseEntity<AccountRetrieverResponseDto> accountDetails, Map<UUID, ProductResponseDto> inMemoryProductCache) {

                // String eodStatus = EODStatusEnum.Failed.name(); //Set to failed by default
                StringBuilder eodErrorMessage = new StringBuilder();

                log.info("EodActivitiesService | Processing repayment for loan ID [{}]", schedule.getLoanId());

                LoanModel loan = loanRepository.findByLoanId(schedule.getLoanId()).get();

                BigDecimal customerAvailableBalance = BigDecimal.ZERO;

                RepaymentProcessingResult repaymentResult = RepaymentProcessingResult.builder()
                                .status(EODStatusEnum.Failed) // Failed until proven otherwise
                                .message("Not Processed")
                                .build();

                if (schedule.getPaymentStatus() != LoanRepaymentStatus.PAID) {

                        if (accountDetails == null || accountDetails.getBody() == null
                                        || accountDetails.getBody().getValue() == null) {

                                throw new LoanRepaymentException(
                                                String.format("Repayment Account %s for Loan Account: %s not found",
                                                                loan.getRepaymentAcct(), loan.getLoanAccount()));
                        }

                        AccountRetrieverResponseDto.AccountValue account = accountDetails.getBody().getValue();

                        customerAvailableBalance = account.getAvailableBalance()
                                        .subtract(account.getMinBalance());

                        if (customerAvailableBalance.compareTo(BigDecimal.ZERO) <= 0.0) {

                                log.info("EodActivitiesService | skipped : {} | Insufficient balance in customer account",
                                                loan.getRepaymentAcct());

                                repaymentResult.setStatus(EODStatusEnum.Successful);
                                repaymentResult.appendMessage(String.format(
                                                "Insufficient balance in customer account %s | balance %.2f",
                                                loan.getRepaymentAcct(), account.getAvailableBalance()));

                        } else {

                                //Removing PND status 
                                //TODO: check first if account is in PND
                                try {
                                        //Only remove if account has debit freeze
                                        if(accountDetails.getBody().getValue().getFreezeCode().equals("002")) {

                                                AccountUpdateRequestDto accountUpdateRequestDto = new AccountUpdateRequestDto();
                                                accountUpdateRequestDto.setAccountUuid(accountDetails.getBody().getValue().getAccountUUID().toString());
                                                accountUpdateRequestDto.setPnd(false);
                                                log.info("EodActivitiesService | turn off post no debit on account: {}",
                                                        objectMapper.writeValueAsString(accountUpdateRequestDto));
                                                ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
                                                        .updateAccount(accountUpdateRequestDto, accessToken);
                                        }
                                } catch (Exception e) {
                                        log.error("EodActivitiesService | Error removing PND status for account: " + loan.getRepaymentAcct(), e);
                                }


                                BigDecimal totalOwed = schedule.getTotalAmountPaid() != null
                                                ? schedule.getTotalAmount().subtract(schedule.getTotalAmountPaid())
                                                : schedule.getTotalAmount();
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

                                if (LoanRepaymentStatus.DUE == schedule.getPaymentStatus()) {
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
                                } else if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {

                                        totalOwed = schedule.getTotalAmount().subtract(schedule.getTotalAmountPaid());
                                        totalInterestOwed = schedule.getInterest().subtract(schedule.getInterestPaid());
                                        totalPrincipalOwed = schedule.getPrincipal()
                                                        .subtract(schedule.getPrincipalPaid());
                                        // totalChargesOwed = schedule.getFees().subtract(schedule.getFeesPaid());
                                        // totalTaxesOwed = schedule.getTaxes().subtract(schedule.getTaxesPaid());
                                } else if (schedule.getPaymentStatus() == LoanRepaymentStatus.LATE) {

                                        totalPenalty = schedule.getPenaltyPaid() != null ? schedule.getPenalty().subtract(schedule.getPenaltyPaid()) : schedule.getPenalty();

                                        if(totalPenalty == null) {
                                                totalPenalty = BigDecimal.ZERO;
                                        }
                                }

                                log.info("EodActivitiesService | Loan ID [{}] | Interest [{}] | Principal [{}]",
                                                loan.getLoanId(), totalInterestOwed,
                                                totalPrincipalOwed);

                                if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
                                        totalOwed = totalOwed.add(totalPenalty);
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
                                if (totalOwed.compareTo(BigDecimal.ZERO) > 0 && totalOwed.compareTo(customerAvailableBalance) <= 0) {

                                        log.info("EodActivitiesService | Attempting Full Repayment Total owed ["
                                                        + totalOwed + "] Customer Available Balance + ["
                                                        + customerAvailableBalance
                                                        + "] for loan ID ["
                                                        + loan.getLoanId() + "]");

                                        try {
                                                if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
                                                        RepaymentTransactionProcessingResult penaltyPaymentResult = postPenaltyPaymentJournal(
                                                                        loan, totalPenalty, productResponseDto);


                                                        if(penaltyPaymentResult.getJournalResponseStatus() != null &&
                                                                        !penaltyPaymentResult.getJournalResponseStatus().is_posting_success()) {
                                                                throw new LoanRepaymentException(penaltyPaymentResult.getEodMessage() + " | request: " + objectMapper.writeValueAsString(penaltyPaymentResult.getTransactionJournal()) +
                                                                        ", response: " + penaltyPaymentResult.getJournalResponseStatus().getJournal_response_body());
                                                        }

                                                        repaymentResult.appendMessage(penaltyPaymentResult.getEodMessage());
                                                        repaymentResult.setPenaltyRepaymentAmount(totalPenalty);

                                                        schedule.setPenaltyPaid(schedule.getPenaltyPaid() != null ? schedule.getPenaltyPaid().add(totalPenalty) : totalPenalty);
                                                        schedule = loanRepaymentScheduleRepository.save(schedule);

                                                }

                                                if(totalRepaymentAmount.compareTo(BigDecimal.ZERO) > 0) {

                                                        RepaymentTransactionProcessingResult result = null;

                                                        if(totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0 && totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                result = postPrincipalAndInterestPaymentJournal(
                                                                        loan, roundBigDecimalAmount(totalPrincipalOwed), roundBigDecimalAmount(totalInterestOwed), productResponseDto, false);

                                                        } else if(totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                result = postPrincipalPaymentJournal(
                                                                        loan, roundBigDecimalAmount(totalPrincipalOwed), productResponseDto);

                                                        } else if(totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                result = postInterestPaymentJournal(
                                                                        loan, roundBigDecimalAmount(totalInterestOwed), productResponseDto);
                                                        }


                                                        if (result.getJournalResponseStatus() != null &&
                                                                !result.getJournalResponseStatus().is_posting_success()) {
                                                                throw new LoanRepaymentException(result.getEodMessage() + " | request: " + objectMapper.writeValueAsString(result.getTransactionJournal()) +
                                                                        ", response: " + result.getJournalResponseStatus().getJournal_response_body());
                                                        }

                                                        repaymentResult.setStatus(result.getEodStatus());
                                                        repaymentResult.appendMessage(result.getEodMessage());
                                                        repaymentResult.setTotalRepaymentAmount(totalOwed);
                                                        repaymentResult.setPrincipalRepaymentAmount(totalPrincipalOwed);
                                                        repaymentResult.setInterestRepaymentAmount(totalInterestOwed);

                                                        schedule.setInterestPaid(schedule.getInterestPaid() != null ? schedule.getInterestPaid().add(totalInterestOwed) : totalInterestOwed);
                                                        schedule.setTotalAmountPaid(schedule.getTotalAmountPaid() != null ? schedule.getTotalAmountPaid().add(totalOwed) : totalOwed);
                                                        schedule.setPrincipalPaid(schedule.getPrincipalPaid() != null ? schedule.getPrincipalPaid().add(totalPrincipalOwed) : totalPrincipalOwed);
                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PAID);

                                                        loanRepaymentScheduleRepository.save(schedule);
                                                }


                                        } catch (Exception e) {
                                                log.error("EodActivitiesService | Error processing full repayment interest for loan ID ["
                                                                + loan.getLoanAccount() + "]", e);

                                                // eodStatus = EODStatusEnum.Failed.name();
                                                eodErrorMessage.append(String.format(
                                                                "\nEodActivitiesService | Error processing full repayment for loan ID [ %s ] | %s",
                                                                loan.getLoanAccount(),
                                                                CommonUtil.getStackTraceAsString(e, 100 )));

                                                throw new InternalErrorException(eodErrorMessage.toString());
                                        }
                                // Attempt partial payments
                                } else {

                                        log.info("EodActivitiesService | Attempting partial payment Total owed ["
                                                        + totalOwed + "] Payable amount + ["
                                                        + customerAvailableBalance
                                                        + "] for loan ID ["
                                                        + loan.getLoanId() + "]");

                                        // Scenario 2: Payment covers some principal and total (interest + penalty)
                                        if (customerAvailableBalance.compareTo(totalInterestOwed.add(totalPenalty)) > 0) {

                                                try {
                                                        if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
                                                                RepaymentTransactionProcessingResult penaltyPaymentResult = postPenaltyPaymentJournal(
                                                                        loan, totalPenalty, productResponseDto);

                                                                if (penaltyPaymentResult.getJournalResponseStatus() != null &&
                                                                        !penaltyPaymentResult.getJournalResponseStatus().is_posting_success()) {
                                                                        throw new LoanRepaymentException(penaltyPaymentResult.getEodMessage() + " | request: " + objectMapper.writeValueAsString(penaltyPaymentResult.getTransactionJournal()) +
                                                                                ", response: " + penaltyPaymentResult.getJournalResponseStatus().getJournal_response_body());
                                                                }


                                                                repaymentResult.appendMessage(penaltyPaymentResult.getEodMessage());
                                                                repaymentResult.setPenaltyRepaymentAmount(totalPenalty);

                                                                schedule.setPenaltyPaid(schedule.getPenaltyPaid() != null ? schedule.getPenaltyPaid().add(totalPenalty) : totalPenalty);
                                                                loanRepaymentScheduleRepository.save(schedule);


                                                        }

                                                        BigDecimal balanceAfterPenalty = customerAvailableBalance
                                                                .subtract(totalPenalty);

                                                        BigDecimal partialPrincipalPayment = balanceAfterPenalty
                                                                .subtract(totalInterestOwed);

                                                        if (balanceAfterPenalty.compareTo(BigDecimal.ZERO) > 0) {

                                                                RepaymentTransactionProcessingResult result;

                                                                if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                        result = postPrincipalAndInterestPaymentJournal(
                                                                                loan, roundBigDecimalAmount(partialPrincipalPayment), roundBigDecimalAmount(totalInterestOwed), productResponseDto, false);
                                                                } else {
                                                                        result = postPrincipalPaymentJournal(
                                                                                loan, roundBigDecimalAmount(totalPrincipalOwed), productResponseDto);

                                                                }

                                                                if (balanceAfterPenalty.compareTo(BigDecimal.ZERO) > 0 && totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                        result = postPrincipalAndInterestPaymentJournal(
                                                                                loan, roundBigDecimalAmount(partialPrincipalPayment), roundBigDecimalAmount(totalInterestOwed), productResponseDto, false);

                                                                } else if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                        result = postInterestPaymentJournal(
                                                                                loan, roundBigDecimalAmount(totalInterestOwed), productResponseDto);
                                                                }


                                                                if (result.getJournalResponseStatus() != null &&
                                                                        !result.getJournalResponseStatus().is_posting_success()) {
                                                                        throw new LoanRepaymentException(result.getEodMessage() + " | request: " + objectMapper.writeValueAsString(result.getTransactionJournal()) +
                                                                                ", response: " + result.getJournalResponseStatus().getJournal_response_body());
                                                                }

                                                                repaymentResult.setStatus(result.getEodStatus());
                                                                repaymentResult.appendMessage(result.getEodMessage());
                                                                repaymentResult.setTotalRepaymentAmount(customerAvailableBalance);
                                                                repaymentResult.setPrincipalRepaymentAmount(partialPrincipalPayment);
                                                                repaymentResult.setInterestRepaymentAmount(totalInterestOwed);

                                                                schedule.setInterestPaid(schedule.getInterestPaid() != null ? schedule.getInterestPaid().add(totalInterestOwed) : totalInterestOwed);
                                                                schedule.setTotalAmountPaid(schedule.getTotalAmountPaid() != null ? schedule.getTotalAmountPaid().add(customerAvailableBalance) : customerAvailableBalance);
                                                                schedule.setPrincipalPaid(schedule.getPrincipalPaid() != null ? schedule.getPrincipalPaid().add(partialPrincipalPayment) : partialPrincipalPayment);
                                                                schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);

                                                                loanRepaymentScheduleRepository.save(schedule);
                                                        }

                                                } catch (Exception e) {
                                                        log.error("EodActivitiesService | Error paying paying partial principal and full interest for loan ID ["
                                                                + loan.getLoanAccount() + "]", e);

                                                        // eodStatus = EODStatusEnum.Failed.name();
                                                        eodErrorMessage.append(String.format(
                                                                "\nEodActivitiesService | Error paying partial principal and full interest for loan ID [ %s ] | %s",
                                                                loan.getLoanAccount(),
                                                                CommonUtil.getStackTraceAsString(e, 4)));

                                                        throw new InternalErrorException(eodErrorMessage.toString());
                                                }
                                        // Scenario 3: Pay off some interest only if no penalty
                                        } else if(totalInterestOwed.compareTo(BigDecimal.ZERO) > 0 && totalPenalty.compareTo(BigDecimal.ZERO) == 0) {
                                                try {



                                                        RepaymentTransactionProcessingResult result= postInterestPaymentJournal(
                                                                        loan, roundBigDecimalAmount(customerAvailableBalance), productResponseDto);


                                                        if (result.getJournalResponseStatus() != null &&
                                                                !result.getJournalResponseStatus().is_posting_success()) {
                                                                throw new LoanRepaymentException(result.getEodMessage() + " | request: " + objectMapper.writeValueAsString(result.getTransactionJournal()) +
                                                                        ", response: " + result.getJournalResponseStatus().getJournal_response_body());
                                                        }

                                                        repaymentResult.setStatus(result.getEodStatus());
                                                        repaymentResult.appendMessage(result.getEodMessage());
                                                        repaymentResult.setTotalRepaymentAmount(customerAvailableBalance);
                                                        repaymentResult.setPrincipalRepaymentAmount(BigDecimal.ZERO);
                                                        repaymentResult.setInterestRepaymentAmount(customerAvailableBalance);

                                                        schedule.setInterestPaid(schedule.getInterestPaid() != null ? schedule.getInterestPaid().add(customerAvailableBalance) : customerAvailableBalance);
                                                        schedule.setTotalAmountPaid(schedule.getTotalAmountPaid() != null ? schedule.getTotalAmountPaid().add(customerAvailableBalance) : customerAvailableBalance);
                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);

                                                        loanRepaymentScheduleRepository.save(schedule);

                                                } catch (Exception e) {
                                                        log.error("EodActivitiesService | Error paying paying partial principal and full interest for loan ID ["
                                                                + loan.getLoanAccount() + "]", e);

                                                        // eodStatus = EODStatusEnum.Failed.name();
                                                        eodErrorMessage.append(String.format(
                                                                "\nEodActivitiesService | Error paying partial principal and full interest for loan ID [ %s ] | %s",
                                                                loan.getLoanAccount(),
                                                                CommonUtil.getStackTraceAsString(e, 4)));

                                                        throw new InternalErrorException(eodErrorMessage.toString());
                                                }

                                        // Scenario 4: Customer can cover some interest and all penalty
                                        } else if (customerAvailableBalance.compareTo(totalPenalty) > 0
                                                        && totalPenalty.compareTo(BigDecimal.ZERO) > 0) {

                                                try {
                                                        RepaymentTransactionProcessingResult penaltyPaymentResult = postPenaltyPaymentJournal(
                                                                        loan, totalPenalty, productResponseDto);

                                                        if(penaltyPaymentResult.getJournalResponseStatus() != null &&
                                                                        !penaltyPaymentResult.getJournalResponseStatus().is_posting_success()) {
                                                                throw new LoanRepaymentException(penaltyPaymentResult.getEodMessage() + " | request: " + objectMapper.writeValueAsString(penaltyPaymentResult.getTransactionJournal()) +
                                                                        ", response: " + penaltyPaymentResult.getJournalResponseStatus().getJournal_response_body());
                                                        }

                                                        repaymentResult.appendMessage(penaltyPaymentResult.getEodMessage());
                                                        repaymentResult.setPenaltyRepaymentAmount(totalPenalty);

                                                        schedule.setPenaltyPaid(schedule.getPenaltyPaid() != null ? schedule.getPenaltyPaid().add(totalPenalty) : totalPenalty);
                                                        loanRepaymentScheduleRepository.save(schedule);

                                                        BigDecimal partialInterestPayment = customerAvailableBalance
                                                                        .subtract(totalPenalty);

                                                        RepaymentTransactionProcessingResult result = postInterestPaymentJournal(loan,
                                                                        roundBigDecimalAmount(partialInterestPayment),
                                                                        productResponseDto);

                                                        if(result.getJournalResponseStatus() != null &&
                                                                !result.getJournalResponseStatus().is_posting_success()) {
                                                                throw new LoanRepaymentException(result.getEodMessage() + " | request: " + objectMapper.writeValueAsString(result.getTransactionJournal()) +
                                                                        ", response: " + result.getJournalResponseStatus().getJournal_response_body());
                                                        }

                                                        repaymentResult.setStatus(result.getEodStatus());
                                                        repaymentResult.appendMessage(result.getEodMessage());
                                                        repaymentResult.setTotalRepaymentAmount(customerAvailableBalance);
                                                        repaymentResult.setInterestRepaymentAmount(partialInterestPayment);

                                                        schedule.setInterestAccrued(schedule.getInterestAccrued().subtract(partialInterestPayment));

                                                        schedule.setTotalAmountPaid(schedule.getTotalAmountPaid() != null ? schedule.getTotalAmountPaid().add(customerAvailableBalance) : customerAvailableBalance);
                                                        schedule.setInterestPaid(schedule.getInterestPaid() != null ? schedule.getInterestPaid().add(partialInterestPayment) : partialInterestPayment);
                                                        schedule.setPenaltyPaid(schedule.getPenaltyPaid() != null ? schedule.getPenaltyPaid().add(totalPenalty) : totalPenalty);
                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);

                                                        loanRepaymentScheduleRepository.save(schedule);

                                                } catch (Exception e) {
                                                        log.error("EodActivitiesService | Error paying paying partial interest for loan ID ["
                                                                        + loan.getLoanAccount() + "]", e);

                                                        // eodStatus = EODStatusEnum.Failed.name();
                                                        eodErrorMessage.append(String.format(
                                                                        "\nEodActivitiesService | Error paying partial interest for loan ID [ %s ] | %s",
                                                                        loan.getLoanAccount(),
                                                                        CommonUtil.getStackTraceAsString(e, 4)));

                                                        throw new InternalErrorException(eodErrorMessage.toString());
                                                }

                                        // Scenario 5: Customer can only cover some penalty
                                        } else if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {

                                                try {
                                                        RepaymentTransactionProcessingResult penaltyPaymentResult  = postPenaltyPaymentJournal(
                                                                        loan, customerAvailableBalance, productResponseDto);

                                                        if(penaltyPaymentResult.getJournalResponseStatus() != null &&
                                                                        !penaltyPaymentResult.getJournalResponseStatus().is_posting_success()) {
                                                                throw new LoanRepaymentException(penaltyPaymentResult.getEodMessage() + " | request: " + penaltyPaymentResult.getTransactionJournal()  +
                                                                        ", response: " +  penaltyPaymentResult.getJournalResponseStatus().getJournal_response_body());
                                                        }


                                                        repaymentResult.setStatus(penaltyPaymentResult.getEodStatus());
                                                        repaymentResult.appendMessage(penaltyPaymentResult.getEodMessage());
                                                        repaymentResult.setPenaltyRepaymentAmount(customerAvailableBalance);

                                                        schedule.setTotalAmountPaid(schedule.getTotalAmountPaid() != null ? schedule.getTotalAmountPaid().add(customerAvailableBalance) : customerAvailableBalance);
                                                        schedule.setPenaltyPaid(schedule.getPenaltyPaid() != null ? schedule.getPenaltyPaid().add(customerAvailableBalance): customerAvailableBalance);
                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
                                                        loanRepaymentScheduleRepository.save(schedule);

                                                } catch (Exception e) {
                                                        log.error(
                                                                        "EodActivitiesService | Error paying partial penalty for loan ID ["
                                                                                        + loan.getLoanAccount()
                                                                                        + "]",
                                                                        e);

                                                        eodErrorMessage.append(String.format(
                                                                        "\nEodActivitiesService | Error paying penalty for loan ID [%s]: %s",
                                                                        loan.getLoanAccount(),
                                                                        CommonUtil.getStackTraceAsString(e, 4)));

                                                        throw new InternalErrorException(eodErrorMessage.toString());
                                                }

                                        }

                                }

                        }
                }

                return repaymentResult;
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

                try {
                        EODLogDto eodLogDto = new EODLogDto();
                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
                        eodLogDto.setLogData(List.of(eodLogDataDto));

                        eodActivityLoggingClient.logEODActivity(eodLogDto);

                        
                       // Run notification if Activity has ended 
                        if(hasActivityRunEnded){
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

        private RepaymentTransactionProcessingResult postPenaltyPaymentJournal(LoanModel loan, BigDecimal penalty, ProductResponseDto productResponseDto) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                EODStatusEnum eodStatus = null;
                String eodMessage = null;
                JournalResponseStatus response = null;
                TransactionJournalDto transactionJournalDto = null;

                try {
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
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
                                                        .creditNarration("Penalty Repayment - Loan "
                                                                        + loan.getProductName() + " - Loan Ref "
                                                                        + loan.getLoanAccount())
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
                                        .debitNarration("Penalty Repayment - Loan " + loan.getProductName()
                                                        + " - Loan Ref " + loan.getLoanAccount())
                                        .debitAmount(penalty)
                                        .build();

                        transactionJournalDto = TransactionJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(loan.getCreatedBy())
                                        .approvedBy(loan.getReviewedBy())
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                        .approvedByBranchCode(loan.getReviewerBranch())
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(loan.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .loanContractId(loan.getLoanAccount())
                                        .isFuture(false)
                                        .isCrossCurrency(false)
                                        .creditEntries(creditEntries)
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        response = loanDisbursementService
                                        .postJournalEntry(transactionJournalDto);
                        log.info("EodActivitiesService | Penalty accrual journal posted | ", response);

                        eodStatus = EODStatusEnum.Successful;
                        eodMessage = "Penalty repayment success for [" + loan.getLoanAccount() + "]";

                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " on loan product: " + productResponseDto.getResponseData().getName(), e);

                        eodMessage = "Penalty repayment failed for [" + loan.getLoanAccount() + "] FAILED | on loan product: " + productResponseDto.getResponseData().getName() + ", "
                                        + CommonUtil.getStackTraceAsString(e, 4);


                        throw new LoanRepaymentException(eodMessage);
                }

                return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, response, transactionJournalDto);
        }

        private RepaymentTransactionProcessingResult postInterestPaymentJournal(LoanModel loan, BigDecimal amountPaid,
                        ProductResponseDto productResponseDto) {

                log.info("EodActivitiesService | Processing interest payment for Approver branch [{}]",
                                loan.getReviewerBranch());

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                EODStatusEnum eodStatus = null;
                String eodMessage = null;
                JournalResponseStatus journalResponseStatus = null;
                TransactionJournalDto transactionJournalDto = null;

                try {

                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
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
                                                        .creditNarration("Interest Payment - Loan "
                                                                        + loan.getProductName() + " - Loan Ref "
                                                                        + loan.getLoanAccount())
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
                                        .debitNarration("Interest Payment - Loan " + loan.getProductName()
                                                        + " - Loan Ref " + loan.getLoanAccount())
                                        .debitAmount(amountPaid)
                                        .build();

                        transactionJournalDto = TransactionJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(loan.getCreatedBy())
                                        .approvedBy(loan.getReviewedBy())
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .loanContractId(loan.getLoanId().toString())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                        .approvedByBranchCode(loan.getReviewerBranch())
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(loan.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .loanContractId(loan.getLoanAccount())
                                        .isFuture(false)
                                        .isCrossCurrency(false)
                                        .creditEntries(creditEntries)
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        journalResponseStatus = loanDisbursementService
                                        .postJournalEntry(transactionJournalDto);

                        eodStatus = EODStatusEnum.Successful;
                        eodMessage = "\nInterest repayment success for [" + loan.getLoanAccount() + "]";

                        log.info("EodActivitiesService | Interest payment journal posted | {}",
                                        journalResponseStatus.getJournal_response_body());
                } catch (Exception e) {
                        eodMessage = "Interest repayment failed for [" + loan.getLoanAccount() + "] on loan product: " + productResponseDto.getResponseData().getName() +  ", "
                                        + CommonUtil.getStackTraceAsString(e, 4);

                        log.error("EodActivitiesService | Error processing interest payment | " + amountPaid + " on loan product: " + productResponseDto.getResponseData().getName(), e);


                        throw new LoanRepaymentException(eodMessage);
                }

                return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, journalResponseStatus, transactionJournalDto);
        }

        private RepaymentTransactionProcessingResult postPrincipalPaymentJournal(LoanModel loan,
                                                                                 BigDecimal principalAmount, ProductResponseDto productResponseDto) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                EODStatusEnum eodStatus = null;
                String eodMessage = null;
                JournalResponseStatus journalResponseStatus = null;
                TransactionJournalDto transactionJournalDto = null;

                try {



                        CreditEntries creditEntry = CreditEntries.builder()
                                        .creditAccountNumber(loan.getLoanAccount())
                                        .creditNarration("Principal Payment - Loan "
                                                        + loan.getProductName() + " - Loan Ref "
                                                        + loan.getLoanAccount())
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
                                        .debitNarration("Principal Payment - Loan " + loan.getProductName()
                                                        + " - Loan Ref " + loan.getLoanAccount())
                                        .debitAmount(principalAmount)
                                        .build();

                        transactionJournalDto = TransactionJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(loan.getCreatedBy())
                                        .approvedBy(loan.getReviewedBy())
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                        .approvedByBranchCode(loan.getReviewerBranch())
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(loan.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .loanContractId(loan.getLoanAccount())
                                        .isFuture(false)
                                        .isCrossCurrency(false)
                                        .creditEntries(creditEntries)
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        journalResponseStatus = loanDisbursementService
                                        .postJournalEntry(transactionJournalDto);

                        eodStatus = EODStatusEnum.Successful;
                        eodMessage = "\nPrincipal Repayment success for [" + loan.getLoanAccount() + "]";

                        log.info("EodActivitiesService | Principal payment journal posted | {}",
                                        journalResponseStatus.getJournal_response_body());
                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing principal payment | "
                                        + principalAmount + " on loan product: " + productResponseDto.getResponseData().getName(), e);

                        eodMessage = "Principal repayment failed for [" + loan.getLoanAccount() + "] on loan product: " + productResponseDto.getResponseData().getName() +  ", "
                                        + CommonUtil.getStackTraceAsString(e, 4);

                        throw new LoanRepaymentException(eodMessage);
                }

                return new RepaymentTransactionProcessingResult(eodStatus, eodMessage, journalResponseStatus, transactionJournalDto);
        }

        private RepaymentTransactionProcessingResult postPrincipalAndInterestPaymentJournal(LoanModel loan,
                                                                                            BigDecimal principalAmount, BigDecimal interestAmount, ProductResponseDto productResponseDto, boolean isPartialPayment) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                EODStatusEnum eodStatus = null;
                String eodMessage = null;
                JournalResponseStatus journalResponseStatus = null;
                TransactionJournalDto transactionJournalDto = null;

                try {



                        CreditEntries creditEntry = CreditEntries.builder()
                                .creditAccountNumber(loan.getLoanAccount())
                                .creditNarration((isPartialPayment ? "Partial " : "") + "Principal Payment - Loan "
                                        + loan.getProductName() + " - Loan Ref "
                                        + loan.getLoanAccount() + (isPartialPayment ? " - Partial" : ""))
                                .creditAmount(principalAmount)
                                .build();

                        creditEntries.add(creditEntry);


                        Optional<AccountingEntryDto> interestAccountingEntry = CommonUtil
                                .findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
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
                                                        .creditNarration("Interest Payment - Loan "
                                                                + loan.getProductName() + " - Loan Ref "
                                                                + loan.getLoanAccount())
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
                                .debitNarration((isPartialPayment ? "Partial " : "") + "Principal and Interest Payment - Loan " + loan.getProductName()
                                        + " - Loan Ref " + loan.getLoanAccount() )
                                .debitAmount(principalAmount.add(interestAmount))
                                .build();

                        transactionJournalDto = TransactionJournalDto.builder()
                                .requestId(UUID.randomUUID().toString())
                                .initiatedBy(loan.getCreatedBy())
                                .approvedBy(loan.getReviewedBy())
                                .transactionCategory(TRANSACTION_CATEGORY)
                                .transactionSource(TRANSACTION_SOURCE)
                                .transactionSubSource(TRANSACTION_SUBSOURCE)
                                .initiatedByBranchCode(loan.getInitiatorBranch())
                                .approvedByBranchCode(loan.getReviewerBranch())
                                .thirdPartySource(SYSTEM_NAME)
                                .currencyCode(loan.getCurrency())
                                .approvedDate(getUTCDateTimeStamp())
                                .initiatedDate(getUTCDateTimeStamp())
                                .valueDate(getUTCDateTimeStamp())
                                .loanContractId(loan.getLoanAccount())
                                .isFuture(false)
                                .isCrossCurrency(false)
                                .creditEntries(creditEntries)
                                .debitEntries(List.of(debitEntries))
                                .build();

                        journalResponseStatus = loanDisbursementService
                                .postJournalEntry(transactionJournalDto);

                        eodStatus = EODStatusEnum.Successful;
                        eodMessage = "\n" + (isPartialPayment ? "Partial " : "")  +  "Principal and Interest Repayment success for [" + loan.getLoanAccount() + "] ";

                        log.info("EodActivitiesService | Principal and Interest payment journal posted | {}" + (isPartialPayment ? " - Partial" : ""),
                                journalResponseStatus.getJournal_response_body());
                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing principal payment | "
                                + principalAmount + " on loan product: " + productResponseDto.getResponseData().getName(), e);

                        eodMessage = (isPartialPayment ? "Partial " : "") + "Principal and Interest repayment failed for [" + loan.getLoanAccount() + "] on loan product: " + productResponseDto.getResponseData().getName() +  ", "
                                + CommonUtil.getStackTraceAsString(e, 4);

                        throw new LoanRepaymentException(eodMessage);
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
                        ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto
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
                        ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto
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
                                                                                .approvedDate(getUTCDateTimeStamp())
                                                                                .initiatedDate(getUTCDateTimeStamp())
                                                                                .valueDate(getUTCDateTimeStamp())
                                                                                .loanContractId(loan.getLoanAccount())
                                                                                .isFuture(false)
                                                                                .isCrossCurrency(false)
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
