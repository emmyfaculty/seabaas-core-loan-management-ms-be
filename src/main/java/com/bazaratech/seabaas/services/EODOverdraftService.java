package com.bazaratech.seabaas.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.client.account.balances.OpeningAndCloseingBalanceClient;
import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.account.management.ExpireOverdraftRequestDto;
import com.bazaratech.seabaas.client.account.management.ExpireOverdraftResponseDto;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.eod.ActivityLogging.EODActivityLoggingClient;
import com.bazaratech.seabaas.client.eod.EndofCycleNotification.EODActivityEndNotificationClient;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.transactions.TransactionsByAccountRetrieverClient;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.EODEndNotificationDto;
import com.bazaratech.seabaas.dto.request.EODLogDataDto;
import com.bazaratech.seabaas.dto.request.EODLogDto;
import com.bazaratech.seabaas.dto.request.EODOverdraftLogObjectDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.request.OverdraftTransactionDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.request.UpdateActivityRunStatusRequestDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.dto.response.TransactionResponseBodyDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.EODStatusEnum;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.enums.OverdraftRolloverSpecificationEnum;
import com.bazaratech.seabaas.enums.OverdraftTransactionTypeEnum;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.lms.EODOverdraftRecordModel;
import com.bazaratech.seabaas.model.lms.OverdraftContractModel;
import com.bazaratech.seabaas.model.lms.OverdraftSessionModel;
import com.bazaratech.seabaas.repository.cams.CamsOverdraftBalanceRepository;
import com.bazaratech.seabaas.repository.lms.EODOverdraftCapitalizationRecordRepository;
import com.bazaratech.seabaas.repository.lms.EODOverdraftRecordRepository;
import com.bazaratech.seabaas.repository.lms.OverdraftContractRepository;
import com.bazaratech.seabaas.repository.lms.OverdraftSessionRepository;
import com.bazaratech.seabaas.services.model.AccrualTransactionProcessingResult;
import com.bazaratech.seabaas.services.model.OverdraftAccrualTransactionProcessingResult;
import com.bazaratech.seabaas.util.CommonUtil;
import static com.bazaratech.seabaas.util.CommonUtil.DECIMAL_RESOLUTION;
import static com.bazaratech.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static com.bazaratech.seabaas.util.Constants.EOC_KAFKA_TOPIC;
import static com.bazaratech.seabaas.util.Constants.EOD_OVERDRAFT_ACCRUALS;
import static com.bazaratech.seabaas.util.Constants.EOD_OVERDRAFT_CAPITALIZATION;
import static com.bazaratech.seabaas.util.Constants.SYSTEM_NAME;
import static com.bazaratech.seabaas.util.Constants.TRANSACTION_CATEGORY_SYSTEM;
import static com.bazaratech.seabaas.util.Constants.TRANSACTION_SOURCE;
import static com.bazaratech.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class EODOverdraftService {

        private static final Logger log = LoggerFactory.getLogger(EODOverdraftService.class);

        private final RetrieveProductCreditFactoryDetails productDetails;
        private final OverdraftContractRepository overdraftContractRepository;
        private final OverdraftSessionRepository overdraftSessionRepository;
        private final OverdraftService overdraftService;
        private final LoanDisbursementService loanDisbursementService;
        private final EODActivityLoggingClient eodActivityLoggingClient;
        private final EODActivityEndNotificationClient eoDActivityEndNotificationClient;
        private final AccountRetrieverClient accountRetrieverClient;
        private final AccountManagementClient accountManagementClient;
        private final ObjectMapper objectMapper;
        private final TransactionsByAccountRetrieverClient transactionsByAccountRetrieverClient;
        private final KafkaProducerService kafkaProducer;
        private final EODOverdraftRecordRepository eodOverdraftRecordRepository;
        private final OpeningAndCloseingBalanceClient openingAndCloseingBalanceClient;
        private final EODOverdraftCapitalizationRecordRepository eodOverdraftCapitalizationRecordRepository;
        private final CamsOverdraftBalanceRepository camsOverdraftBalanceRepository;
        private final CommonUtil commonUtil;

        @Autowired
        @Qualifier("eodAsyncExecutor")
        private AsyncTaskExecutor eodAsyncExecutor;

        int totalRepaymentCount = 0;
        int totalRepaymentProcessedCount = 0;
        int totalRepaymentSuccessCount = 0;
        int totalRepaymentFailedCount = 0;
        int totalRepaymentSkippedCount = 0;

        private final String branchCode = "HQ";

        public EODOverdraftService(RetrieveProductCreditFactoryDetails productDetails,
                        OverdraftContractRepository overdraftContractRepository,
                        OverdraftSessionRepository overdraftSessionRepository, OverdraftService overdraftService,
                        LoanDisbursementService loanDisbursementService,
                        EODActivityLoggingClient eodActivityLoggingClient,
                        AccountManagementClient accountManagementClient,
                        EODActivityEndNotificationClient eoDActivityEndNotificationClient,
                        TransactionsByAccountRetrieverClient transactionsByAccountRetrieverClient,
                        OpeningAndCloseingBalanceClient openingAndCloseingBalanceClient,
                        AccountRetrieverClient accountRetrieverClient, ObjectMapper objectMapper,
                        KafkaProducerService kafkaProducer, EODOverdraftRecordRepository eodOverdraftRecordRepository,
                        EODOverdraftCapitalizationRecordRepository eodOverdraftCapitalizationRecordRepository,
                        CamsOverdraftBalanceRepository camsOverdraftBalanceRepository, CommonUtil commonUtil) {
                this.productDetails = productDetails;
                this.overdraftContractRepository = overdraftContractRepository;
                this.overdraftSessionRepository = overdraftSessionRepository;
                this.loanDisbursementService = loanDisbursementService;
                this.eodActivityLoggingClient = eodActivityLoggingClient;
                this.overdraftService = overdraftService;
                this.accountRetrieverClient = accountRetrieverClient;
                this.objectMapper = objectMapper;
                this.accountManagementClient = accountManagementClient;
                this.transactionsByAccountRetrieverClient = transactionsByAccountRetrieverClient;
                this.eoDActivityEndNotificationClient = eoDActivityEndNotificationClient;
                this.kafkaProducer = kafkaProducer;
                this.eodOverdraftRecordRepository = eodOverdraftRecordRepository;
                this.openingAndCloseingBalanceClient = openingAndCloseingBalanceClient;
                this.eodOverdraftCapitalizationRecordRepository = eodOverdraftCapitalizationRecordRepository;
                this.camsOverdraftBalanceRepository = camsOverdraftBalanceRepository;
                this.commonUtil = commonUtil;

        }

        public void overdraftEODAccrualActivities(List<OverdraftContractModel> activeOverdraftContracts,
                        EODRunTriggerDto eodRunTriggerDtoAccrual, Boolean isLast) {

                // check for expired overdraft contracts and set to expired
                for (OverdraftContractModel overdraftContract : activeOverdraftContracts) {
                        if (overdraftContract.getExpiryDate() != null
                                        && overdraftContract.getExpiryDate().isBefore(LocalDateTime.now())) {
                                overdraftContract.setStatus(OverdraftContractStatus.EXPIRED);
                                overdraftContractRepository.save(overdraftContract);

                                log.info("Overdraft Session | Overdraft contract has expired");
                        }

                }

                if (eodRunTriggerDtoAccrual != null) {
                        processOverdraftEODAccrualActivities(eodRunTriggerDtoAccrual, isLast);

                }
        }

        public void overdraftEODCapitalizationActivities(List<OverdraftContractModel> activeOverdraftContracts,
                        EODRunTriggerDto eodRunTriggerDtoCap, Boolean isLast) {

                if (eodRunTriggerDtoCap != null) {
                        processOverdraftEODCapitalizationActivities(eodRunTriggerDtoCap, isLast);

                }

        }

        /////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

        public void processOverdraftEODCapitalizationActivities(EODRunTriggerDto eodRunTriggerDtoCap, Boolean isLast) {

                List<OverdraftSessionModel> activeOverdraftSessions = overdraftSessionRepository
                                .findAllByStatus("ACTIVE");

                EODLogDataDto eodLogDataDtoTemplateCap = initializeEODActivityLogging(eodRunTriggerDtoCap,
                                activeOverdraftSessions.size(), EOD_OVERDRAFT_CAPITALIZATION);

                EODLogDataDto eodLogDataDtoCapitalization = new EODLogDataDto();
                BeanUtils.copyProperties(eodLogDataDtoTemplateCap, eodLogDataDtoCapitalization);
                final int[] countCap = { 0 };

                // Create a list to hold all CompletableFutures
                List<CompletableFuture<Void>> futures = new ArrayList<>();

                for (OverdraftSessionModel overdraftSession : activeOverdraftSessions) {
                        CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {
                                boolean executorIsLast = isLast || (activeOverdraftSessions.size() - 1 == countCap[0]
                                                && activeOverdraftSessions.size() > 1);
                                EODOverdraftLogObjectDto eodLogObjectDtoCap = new EODOverdraftLogObjectDto();

                                OverdraftContractModel overdraftContract = overdraftContractRepository
                                                .findById(overdraftSession.getOverdraftId()).orElse(null);

                                try {
                                        if (overdraftContract == null) {
                                                throw new NotFoundException(
                                                                String.format("Overdraft Contract not found: %s",
                                                                                overdraftSession.getOverdraftId()));
                                        }

                                        if (overdraftContract.getLastCapitalizationDate() != null
                                                        && eodRunTriggerDtoCap.getCoreBankingDate()
                                                                        .getMonth() == overdraftContract
                                                                                        .getLastCapitalizationDate()
                                                                                        .getMonth()) {
                                                // skipping
                                                eodLogDataDtoCapitalization.setLogMessage(String.format(
                                                                "EodActivitiesService | Overdraft Capitalization | Skipping for id:%s already procssed for %s",
                                                                overdraftContract.getAccountNumber(),
                                                                eodRunTriggerDtoCap.getCoreBankingDate().getMonth()));
                                        } else {
                                                String message = overdraftCapitalisation(overdraftContract,
                                                                eodRunTriggerDtoCap.getCoreBankingDate());
                                                eodLogDataDtoCapitalization.setLogMessage(message);
                                        }

                                        eodLogObjectDtoCap = EODOverdraftLogObjectDto.builder()
                                                        .accountNumber(overdraftContract.getAccountNumber())
                                                        .contractId(overdraftContract.getId())
                                                        .reasonForFailure(null)
                                                        .build();
                                        eodLogDataDtoCapitalization.setLogObjects(List.of(eodLogObjectDtoCap));
                                        eodLogDataDtoCapitalization.setTotalSuccessful(1);
                                        eodLogDataDtoCapitalization.setActivityStatus(EODStatusEnum.Successful.name());

                                } catch (Exception e) {

                                        eodLogObjectDtoCap = EODOverdraftLogObjectDto.builder()
                                                        .accountNumber(overdraftContract.getAccountNumber())
                                                        .contractId(overdraftContract.getId())
                                                        .reasonForFailure(e.getMessage())
                                                        .build();
                                        eodLogDataDtoCapitalization.setLogObjects(List.of(eodLogObjectDtoCap));
                                        eodLogDataDtoCapitalization.setLogMessage(String.format(
                                                        "EodActivitiesService | Overdraft Capitalization | Failed Contract id:%s",
                                                        e.getLocalizedMessage()));
                                        eodLogDataDtoCapitalization.setTotalFailed(1);
                                        eodLogDataDtoCapitalization.setActivityStatus(EODStatusEnum.Failed.name());

                                } finally {
                                        countCap[0] += 1;
                                }

                                eodLogDataDtoCapitalization.setHasActivityRunEnded(executorIsLast);
                                eodLogDataDtoCapitalization.setActivityName(EOD_OVERDRAFT_CAPITALIZATION);
                                eodLogDataDtoCapitalization.setTimeStamp(LocalDateTime.now());
                                eodLogDataDtoCapitalization.setLogObjects(List.of(eodLogObjectDtoCap));

                                logEODActivity(eodLogDataDtoCapitalization, executorIsLast);

                                // Run notification if Activity has ended
                                if (executorIsLast) {
                                        EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder()
                                                        .ActivityRunId(eodRunTriggerDtoCap.getEocRunId())
                                                        .Status(true)
                                                        .CurrentlyRunningEoCId(eodRunTriggerDtoCap.getEocRunId())
                                                        .CycleId(eodRunTriggerDtoCap.getEocRunId())
                                                        .BranchCode(eodRunTriggerDtoCap.getBranchCode())
                                                        .BranchName(eodRunTriggerDtoCap.getBranchName())
                                                        .build();
                                        eoDActivityEndNotificationClient
                                                        .logEODEndActivityNotification(eodEndNotificationDto);

                                        // Send notification to Kafka
                                        UpdateActivityRunStatusRequestDto updateActivityRunStatusRequestDto = new UpdateActivityRunStatusRequestDto();
                                        updateActivityRunStatusRequestDto
                                                        .setEocRunId(eodRunTriggerDtoCap.getEocRunId());
                                        updateActivityRunStatusRequestDto
                                                        .setActivityId(eodRunTriggerDtoCap.getActivityId());
                                        updateActivityRunStatusRequestDto.setStatus(EODStatusEnum.Successful.name());
                                        updateActivityRunStatusRequestDto
                                                        .setTotalVolumesToBeProcessed(totalRepaymentCount);
                                        updateActivityRunStatusRequestDto
                                                        .setTotalVolumesProcessed(totalRepaymentProcessedCount);
                                        updateActivityRunStatusRequestDto
                                                        .setTotalVolumesFailed(totalRepaymentFailedCount);
                                        updateActivityRunStatusRequestDto
                                                        .setTotalVolumesSkipped(totalRepaymentSkippedCount);
                                        updateActivityRunStatusRequestDto
                                                        .setTotalVolumePassed(totalRepaymentSuccessCount);

                                        // TODO: store count of all successful and failed activities

                                        kafkaProducer.sendMessage(updateActivityRunStatusRequestDto.toString(),
                                                        EOC_KAFKA_TOPIC);
                                }

                        });
                        futures.add(future);
                }

                // Wait for all futures to complete
                CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

                allOf.join(); // This will block until all futures are complete

                log.info("executing EOD Overdraft Capitalization | processOverdraftEODCapitalizationActivities | all overdraft capitalizations have been processed");

        }

        public void processOverdraftEODAccrualActivities(EODRunTriggerDto eodRunTriggerDtoAccrual, Boolean isLast) {

                List<OverdraftSessionModel> activeOverdraftSessions = overdraftSessionRepository
                                .findAllByStatus("ACTIVE");
                EODLogDataDto eodLogDataDtoTemplateAccrual = initializeEODActivityLogging(eodRunTriggerDtoAccrual,
                                activeOverdraftSessions.size(), EOD_OVERDRAFT_ACCRUALS);

                log.info("EodOverdraftService | processOverdraftEODAccrualActivities | active overdraft session count [{}]",
                                activeOverdraftSessions.size());

                EODLogDataDto eodLogDataDtoAccrual = new EODLogDataDto();
                BeanUtils.copyProperties(eodLogDataDtoTemplateAccrual, eodLogDataDtoAccrual);
                final int[] count = { 0 };

                // Create a list to hold all CompletableFutures
                List<CompletableFuture<Void>> futures = new ArrayList<>();

                for (OverdraftSessionModel overdraftSession : activeOverdraftSessions) {
                        CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {

                                OverdraftSessionModel overdraftSessionModel = overdraftSession;

                                boolean executorIsLast = isLast || (activeOverdraftSessions.size() - 1 == count[0]
                                                && activeOverdraftSessions.size() > 1);
                                EODOverdraftLogObjectDto eodLogObjectDto = new EODOverdraftLogObjectDto();

                                overdraftSessionModel = updateOverdraftTenorExpiryStateBasedOnRolloverSpecification(
                                                overdraftSessionModel, eodLogDataDtoAccrual.getCoreBankingDate());

                                OverdraftContractModel overdraftContract = overdraftContractRepository
                                                .findById(overdraftSessionModel.getOverdraftId()).orElse(null);

                                try {
                                        log.info("EodOverdraftService | processOverdraftEODAccrualActivities | started overdraft accrual processing for overdraft contract {}",
                                                        overdraftSession.getOverdraftId());

                                        if (overdraftContract == null) {
                                                throw new NotFoundException(String.format(
                                                                "Overdraft Contract not found: %s",
                                                                overdraftSessionModel.getOverdraftId()));
                                        }

                                        OverdraftAccrualTransactionProcessingResult result = overdraftInterestAccrual(
                                                        overdraftSessionModel, overdraftContract,
                                                        eodLogDataDtoAccrual.getCoreBankingDate());

                                        AccrualTransactionProcessingResult txnResult = result
                                                        .getTransactionProcessingResult();
                                        BigDecimal calculatedInterest = result.getInterestAccrued();
                                        Integer interestPeriod = result.getNoOfDaysAccrued();
                                        String successMessageLog = result.getMessage();

                                        if (!result.isEodAlreadyRun()) {

                                                eodLogObjectDto = EODOverdraftLogObjectDto.builder()
                                                                .accountNumber(overdraftContract.getAccountNumber())
                                                                .contractId(overdraftSessionModel.getOverdraftId())
                                                                .calculatedInterest(calculatedInterest)
                                                                .interestAccrualLedgerCode(txnResult != null
                                                                                ? txnResult
                                                                                                .getDebitEntries()
                                                                                                .stream()
                                                                                                .map(DebitEntries::getDebitAccountNumber)
                                                                                                .collect(Collectors
                                                                                                                .joining(", "))
                                                                                : "")
                                                                .build();

                                                EODOverdraftRecordModel eodOverdraftRecordmodel = new EODOverdraftRecordModel();
                                                eodOverdraftRecordmodel
                                                                .setOverdraftContractId(overdraftContract.getId());
                                                eodOverdraftRecordmodel.setAccrualDate(
                                                                eodLogDataDtoAccrual.getCoreBankingDate());
                                                eodOverdraftRecordmodel.setAmount(calculatedInterest);
                                                eodOverdraftRecordmodel.setStatus(EODStatusEnum.Successful);
                                                eodOverdraftRecordmodel.setDescription(successMessageLog);

                                                eodOverdraftRecordRepository.save(eodOverdraftRecordmodel);
                                        } else {
                                                eodLogObjectDto = EODOverdraftLogObjectDto.builder()
                                                                .accountNumber(overdraftContract.getAccountNumber())
                                                                .contractId(overdraftSessionModel.getOverdraftId())
                                                                .build();

                                                successMessageLog = "EodActivitiesService | Overdraft accrual | Skipping overdraft accrual already processed successfully";
                                        }

                                        eodLogDataDtoAccrual.setLogObjects(List.of(eodLogObjectDto));
                                        eodLogDataDtoAccrual.setLogMessage(successMessageLog);
                                        eodLogDataDtoAccrual.setTotalSuccessful(1);
                                        eodLogDataDtoAccrual.setActivityStatus(EODStatusEnum.Successful.name());

                                } catch (Exception e) {

                                        log.error("EODOverdraftService | processOverdraftEODAccrualActivities | processing overdraft accrual: "
                                                        + CommonUtil.getStackTraceAsString(e, 200));

                                        eodLogObjectDto = EODOverdraftLogObjectDto.builder()
                                                        .accountNumber(overdraftContract != null
                                                                        ? overdraftContract.getAccountNumber()
                                                                        : "")
                                                        .contractId(overdraftSessionModel.getOverdraftId())
                                                        .reasonForFailure(e.getMessage())
                                                        .build();
                                        eodLogDataDtoAccrual.setLogObjects(List.of(eodLogObjectDto));
                                        eodLogDataDtoAccrual.setLogMessage(String.format(
                                                        "EodActivitiesService | Overdraft accrual | Failed Contract id:%s",
                                                        CommonUtil.getStackTraceAsString(e, 4)));
                                        eodLogDataDtoAccrual.setTotalFailed(1);
                                        eodLogDataDtoAccrual.setActivityStatus(EODStatusEnum.Failed.name());

                                        EODOverdraftRecordModel eodOverdraftRecordmodel = new EODOverdraftRecordModel();
                                        eodOverdraftRecordmodel
                                                        .setOverdraftContractId(overdraftSessionModel.getOverdraftId());
                                        eodOverdraftRecordmodel
                                                        .setAccrualDate(eodLogDataDtoAccrual.getCoreBankingDate());
                                        eodOverdraftRecordmodel.setAmount(BigDecimal.ZERO);
                                        eodOverdraftRecordmodel.setStatus(EODStatusEnum.Failed);
                                        eodOverdraftRecordmodel.setDescription(e.getLocalizedMessage());

                                        eodOverdraftRecordRepository.save(eodOverdraftRecordmodel);
                                } finally {
                                        count[0] += 1;

                                        eodLogDataDtoAccrual.setHasActivityRunEnded(executorIsLast);
                                        eodLogDataDtoAccrual.setActivityName(EOD_OVERDRAFT_ACCRUALS);
                                        eodLogDataDtoAccrual.setTimeStamp(LocalDateTime.now());
                                        eodLogDataDtoAccrual.setLogObjects(List.of(eodLogObjectDto));

                                        logEODActivity(eodLogDataDtoAccrual, executorIsLast);
                                }

                                // Run notification if Activity has ended
                                if (executorIsLast) {
                                        try {
                                                EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto
                                                                .builder()
                                                                .ActivityRunId(eodRunTriggerDtoAccrual.getEocRunId())
                                                                .Status(true)
                                                                .CurrentlyRunningEoCId(
                                                                                eodRunTriggerDtoAccrual.getEocRunId())
                                                                .CycleId(eodRunTriggerDtoAccrual.getEocRunId())
                                                                .BranchCode(eodRunTriggerDtoAccrual.getBranchCode())
                                                                .BranchName(eodRunTriggerDtoAccrual.getBranchName())
                                                                .build();
                                                eoDActivityEndNotificationClient
                                                                .logEODEndActivityNotification(eodEndNotificationDto);
                                        } catch (Exception ex) {
                                                log.error("EODOverdraftService | error logging EOD end Notification : "
                                                                + CommonUtil.getStackTraceAsString(ex, 4));

                                        }
                                }
                        });
                        futures.add(future);
                }

                // Wait for all futures to complete
                CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

                allOf.join(); // This will block until all futures are complete

                log.info("executing EOD Overdraft AccrualService | processOverdraftEODAccrualActivities | all overdraft accruals have been processed");

        }

        private OverdraftSessionModel updateOverdraftTenorExpiryStateBasedOnRolloverSpecification(
                        OverdraftSessionModel overdraftSession, LocalDate coreBankingDate) {

                try {

                        log.info("EodOverdraftService | processOverdraftEODAccrualActivities | started rollover execution for overdraft contract {}",
                                        overdraftSession.getOverdraftId());

                        OverdraftContractModel overdraftContract = overdraftContractRepository
                                        .findById(overdraftSession.getOverdraftId()).orElse(null);

                        // Overdraft contract not found by overdraft id
                        if (overdraftContract == null) {
                                throw new NotFoundException(String.format("Overdraft Contract not found: %s",
                                                overdraftSession.getOverdraftId()));
                        }

                        // check for overdraft tenor expiry and deal based on the rollover specification
                        if (overdraftSession.getDueDate() != null
                                        && overdraftSession.getDueDate().isBefore(coreBankingDate)) {
                                // OverdraftContractModel overdraftContract = overdraftContractRepository
                                // .getReferenceById(overdraftSession.getOverdraftId());

                                if (overdraftContract.getOverdraftRolloverSpecification()
                                                .equals(OverdraftRolloverSpecificationEnum.AUTOMATIC)) {

                                        // expire old session and create new session
                                        overdraftSession.setStatus("EXPIRED");
                                        overdraftSession = overdraftSessionRepository.save(overdraftSession);

                                        OverdraftSessionModel newOverdraftSessionModel = new OverdraftSessionModel();
                                        newOverdraftSessionModel.setOverdraftId(overdraftContract.getId());
                                        newOverdraftSessionModel.setPrincipal(overdraftSession.getPrincipal());
                                        newOverdraftSessionModel
                                                        .setAccruedInterest(
                                                                        overdraftSession.getAccruedInterest());
                                        newOverdraftSessionModel.setPenalty(overdraftSession.getPenalty());
                                        newOverdraftSessionModel
                                                        .setTaxesAndCharges(
                                                                        overdraftSession.getTaxesAndCharges());
                                        BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(
                                                        overdraftContract.getDueDateDurationValue(),
                                                        overdraftContract.getDueDateDuration());
                                        newOverdraftSessionModel
                                                        .setDueDate(coreBankingDate
                                                                        .plusDays(dayDiff.longValue()));
                                        newOverdraftSessionModel.setStatus("ACTIVE");
                                        newOverdraftSessionModel
                                                        .setDateCreated(new Timestamp(
                                                                        System.currentTimeMillis()));
                                        newOverdraftSessionModel.setLastEodDate(coreBankingDate);
                                        overdraftSession = overdraftSessionRepository.save(newOverdraftSessionModel);

                                        log.info("verdraft Tenure expiry | Overdraft contract has expired");

                                } else if (overdraftContract.getOverdraftRolloverSpecification()
                                                .equals(OverdraftRolloverSpecificationEnum.MANUAL)) {
                                        // checking if overdraft has any outstanding balance
                                        BigDecimal currentOverDrawnBalance = camsOverdraftBalanceRepository
                                                        .getCamsOverdraftBalance(overdraftContract.getAccountNumber())
                                                        .getTotalAmount();
                                        if (currentOverDrawnBalance
                                                        .compareTo(BigDecimal.ZERO) < 0) {
                                                // expire old session
                                                overdraftSession.setStatus("EXPIRED");
                                                overdraftSession = overdraftSessionRepository.save(overdraftSession);

                                                log.info("Overdraft Tenure expiry | Overdraft session tenor has ended");

                                                // update account overdraft limit to zero to prevent further withdrawals
                                                ExpireOverdraftRequestDto expireOverdraftRequestDto = ExpireOverdraftRequestDto
                                                                .builder()
                                                                .accountNo(overdraftContract.getAccountNumber())
                                                                .build();

                                                // token = CommonUtil.prependBearerToAccessToken(token);
                                                log.info("Overdraft Tenure expiry | Expire Overdraft Request: {}",
                                                                objectMapper.writeValueAsString(
                                                                                expireOverdraftRequestDto));

                                                ResponseEntity<ExpireOverdraftResponseDto> response = accountManagementClient
                                                                .expireOverdraft(expireOverdraftRequestDto,
                                                                                CommonUtil.prependBearerToAccessToken(
                                                                                                CommonUtil.getCurrentUserToken()));

                                                log.info("Overdraft Tenure expiry | Account Update Response: {}",
                                                                objectMapper.writeValueAsString(
                                                                                response));
                                        } else {

                                                try {

                                                        // Leave session active but prevent customer from making
                                                        // further
                                                        // withdrawals
                                                        ExpireOverdraftRequestDto expireOverdraftRequestDto = ExpireOverdraftRequestDto
                                                                        .builder()
                                                                        .accountNo(overdraftContract.getAccountNumber())
                                                                        .build();

                                                        // token = CommonUtil.prependBearerToAccessToken(token);
                                                        log.info("Overdraft Create | Account Update Request: {}",
                                                                        objectMapper.writeValueAsString(
                                                                                        expireOverdraftRequestDto));
                                                        ResponseEntity<ExpireOverdraftResponseDto> response = accountManagementClient
                                                                        .expireOverdraft(expireOverdraftRequestDto,
                                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                                        CommonUtil.getCurrentUserToken()));

                                                        log.info("Overdraft Tenure expiry | Account Update Response: {}",
                                                                        objectMapper.writeValueAsString(
                                                                                        response));

                                                } catch (Exception e) {
                                                        log.error("Overdraft Tenure expiry  | Error updating account overdraft limit:"
                                                                        + e);
                                                }
                                        }

                                } else if (overdraftContract.getOverdraftRolloverSpecification()
                                                .equals(OverdraftRolloverSpecificationEnum.CREDIT_SWING)) {
                                        overdraftSession.setStatus("EXPIRED");
                                        overdraftSession = overdraftSessionRepository.save(overdraftSession);
                                        log.info("Overdraft Tenure expiry  | Overdraft session tenor has ended");

                                        ResponseEntity<TransactionResponseBodyDto> response = transactionsByAccountRetrieverClient
                                                        .fetchAllTransactionsByAccountIdAndTransactionType(
                                                                        overdraftSession.getDateCreated()
                                                                                        .toString(),
                                                                        overdraftSession.getDueDate()
                                                                                        .toString(),
                                                                        overdraftContract.getAccountNumber(),
                                                                        "CR");

                                        final Boolean[] hasPostiveBalance = { false };
                                        if (response.getStatusCode().is2xxSuccessful()) {
                                                if (!response.getBody().getTransactions().isEmpty()) {
                                                        for (TransactionResponseBodyDto.Transaction transaction : response
                                                                        .getBody()
                                                                        .getTransactions()) {
                                                                if (transaction.getTransactionAmount()
                                                                                .compareTo(BigDecimal.ZERO) > 0) {
                                                                        hasPostiveBalance[0] = true;
                                                                        break;
                                                                }
                                                        }

                                                }
                                        }

                                        if (hasPostiveBalance[0]) {
                                                OverdraftSessionModel newOverdraftSessionModel = new OverdraftSessionModel();
                                                newOverdraftSessionModel
                                                                .setOverdraftId(overdraftContract.getId());
                                                newOverdraftSessionModel
                                                                .setPrincipal(overdraftSession.getPrincipal());
                                                newOverdraftSessionModel
                                                                .setAccruedInterest(
                                                                                overdraftSession.getAccruedInterest());
                                                newOverdraftSessionModel
                                                                .setPenalty(overdraftSession.getPenalty());
                                                newOverdraftSessionModel
                                                                .setTaxesAndCharges(
                                                                                overdraftSession.getTaxesAndCharges());
                                                BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(
                                                                overdraftContract.getDueDateDurationValue(),
                                                                overdraftContract.getDueDateDuration());
                                                newOverdraftSessionModel
                                                                .setDueDate(coreBankingDate
                                                                                .plusDays(dayDiff.longValue()));
                                                newOverdraftSessionModel.setStatus("ACTIVE");
                                                newOverdraftSessionModel
                                                                .setDateCreated(new Timestamp(
                                                                                System.currentTimeMillis()));
                                                newOverdraftSessionModel.setLastEodDate(coreBankingDate);

                                                overdraftSession = overdraftSessionRepository
                                                                .save(newOverdraftSessionModel);
                                        } else {

                                                // update account overdraft limit to zero to prevent further withdrawals
                                                ExpireOverdraftRequestDto expireOverdraftRequestDto = ExpireOverdraftRequestDto
                                                                .builder()
                                                                .accountNo(overdraftContract.getAccountNumber())
                                                                .build();

                                                // token = CommonUtil.prependBearerToAccessToken(token);
                                                log.info("Overdraft Create | Account Update Request: {}",
                                                                objectMapper.writeValueAsString(
                                                                                expireOverdraftRequestDto));
                                                ResponseEntity<ExpireOverdraftResponseDto> response2 = accountManagementClient
                                                                .expireOverdraft(expireOverdraftRequestDto,
                                                                                CommonUtil.prependBearerToAccessToken(
                                                                                                CommonUtil.getCurrentUserToken()));

                                                log.info("Overdraft Tenure expiry | Account Update Response: {}",
                                                                objectMapper.writeValueAsString(
                                                                                response2));

                                        }

                                }

                        } else {
                                log.info("EodOverdraftService | processOverdraftEODAccrualActivities | unable to process overdraft accrual, overdraft session due date is not set... {}",
                                                overdraftSession.getId().toString());
                        }
                } catch (Exception e) {
                        log.error("EODOverdraftService | processOverdraftEODAccrualActivities | Error executing roll over specification: "
                                        + CommonUtil.getStackTraceAsString(e, 4));

                }

                return overdraftSession;
        }

        /////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

        public String overdraftCapitalisation(OverdraftContractModel overdraftContractModel, LocalDate coreBankingDate)
                        throws JsonProcessingException {
                String token = CommonUtil.getCurrentUserToken();

                String eodMessage = "";

                AccountRetrieverResponseDto accountDetails = commonUtil
                                .fetchAccountDetails(overdraftContractModel.getAccountNumber());

                // get active overdraft session
                Optional<OverdraftSessionModel> activeOverdfraftSession = overdraftSessionRepository
                                .findTop1ByOverdraftIdAndStatusOrderByDateCreatedDesc(overdraftContractModel.getId(),
                                                OverdraftContractStatus.ACTIVE.name());

                if (activeOverdfraftSession.isPresent()) {
                        OverdraftSessionModel thisActiveSession = activeOverdfraftSession.get();
                        BigDecimal overdraftAvailable = accountDetails.getValue().getOverDraftLimit();

                        BigDecimal interestToCapitalize = thisActiveSession.getAccruedInterest()
                                        .add(thisActiveSession.getPenalty());
                        // .add(thisActiveSession.getTaxesAndCharges());

                        OverdraftTransactionDto newOverdraftTransaction = new OverdraftTransactionDto();
                        newOverdraftTransaction.setAccountNumber(overdraftContractModel.getAccountNumber());
                        newOverdraftTransaction.setAmount(interestToCapitalize);
                        newOverdraftTransaction.setCustomerId(overdraftContractModel.getCustomerId());
                        newOverdraftTransaction.setNarration("End of Month Capitalization");
                        newOverdraftTransaction.setTransactionType(OverdraftTransactionTypeEnum.Capitalization);
                        newOverdraftTransaction.setTransactionId(java.util.UUID.randomUUID().toString());

                        // update overdraft contract limit to allow for successful capitalization
                        // if (interestToCapitalize.compareTo(overdraftAvailable) > 0) { // this is no
                        // longer needed as CAMS will allow overdraft limit to be increased for
                        // capitalization

                        // try {
                                // Leave session active but prevent customer from making further withdrawals
                                // AccountUpdateRequestDto accountUpdateRequestDto = new AccountUpdateRequestDto();
                                // accountUpdateRequestDto.setAccountUuid(
                                //                 overdraftContractModel.getAccountUUID().toString());

                                // BigDecimal additionalLimit = interestToCapitalize
                                //                 .subtract(accountDetails.getValue().getOverDraftLimit());

                                // accountUpdateRequestDto.setOverdraftLimit(accountDetails.getValue()
                                //                 .getOverDraftLimit().add(additionalLimit));

                                // log.info("Overdraft Capitalisation | Account Update Request: {}",
                                //                 objectMapper.writeValueAsString(
                                //                                 accountUpdateRequestDto));
                                // ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
                                //                 .updateAccount(accountUpdateRequestDto,
                                //                                 CommonUtil.getCurrentUserToken());

                        //         EODOverdraftCapitalizationRecordModel eodOverdraftCapitalizationRecordModel = new EODOverdraftCapitalizationRecordModel();
                        //         eodOverdraftCapitalizationRecordModel
                        //                         .setOverdraftContractId(overdraftContractModel.getId());
                        //         eodOverdraftCapitalizationRecordModel.setCapitalizationDate(LocalDate.now());
                        //         eodOverdraftCapitalizationRecordModel.setStatus(EODStatusEnum.Successful);
                        //         eodOverdraftCapitalizationRecordModel.setAmount(interestToCapitalize);
                        //         eodOverdraftCapitalizationRecordModel
                        //                         .setDescription("Overdraft Capitalization Successful");

                        //         eodOverdraftCapitalizationRecordRepository
                        //                         .save(eodOverdraftCapitalizationRecordModel);

                        // } catch (Exception e) {

                        //         EODOverdraftCapitalizationRecordModel eodOverdraftCapitalizationRecordModel = new EODOverdraftCapitalizationRecordModel();
                        //         eodOverdraftCapitalizationRecordModel
                        //                         .setOverdraftContractId(overdraftContractModel.getId());
                        //         eodOverdraftCapitalizationRecordModel.setCapitalizationDate(LocalDate.now());
                        //         eodOverdraftCapitalizationRecordModel.setStatus(EODStatusEnum.Failed);
                        //         eodOverdraftCapitalizationRecordModel.setAmount(BigDecimal.ZERO);
                        //         eodOverdraftCapitalizationRecordModel.setDescription(e.getLocalizedMessage());

                        //         eodOverdraftCapitalizationRecordRepository
                        //                         .save(eodOverdraftCapitalizationRecordModel);

                        //         log.error("Overdraft Capitalisation | Error updating account overdraft limit:"
                        //                         + e);
                        // }

                        overdraftService.registerOverdraftTransaction(newOverdraftTransaction);

                        // customer's account for interest and penalty...
                        overdraftService.collectOverdraftCapitalization(overdraftContractModel, thisActiveSession,
                                        coreBankingDate);

                        overdraftContractModel.setLastCapitalizationDate(coreBankingDate);
                        overdraftContractRepository.save(overdraftContractModel);

                        return String.format(
                                        "Overdraft Capitialization for - %s - contract on - %s: Capitalized interest .%2f - Month: %s",
                                        overdraftContractModel.getProductName(),
                                        overdraftContractModel.getAccountNumber(), interestToCapitalize,
                                        coreBankingDate.getMonth());

                } else {
                        throw new NotFoundException("No active overdraft session found for this contract");
                }

        }

        public OverdraftAccrualTransactionProcessingResult overdraftInterestAccrual(
                        OverdraftSessionModel overdraftSession, OverdraftContractModel overdraftContract,
                        LocalDate coreBankingDate) {

                AccrualTransactionProcessingResult txnJournalProcessingResult = null;

                BigDecimal overdraftInterest;
                BigDecimal interestPeriod;

                StringBuilder eodMessage = new StringBuilder();

                AccountRetrieverResponseDto accountRetrieverResponseDto = commonUtil
                                .fetchAccountDetails(overdraftContract.getAccountNumber());

                // check if overdraft contract is inactive and has no outstanding balance then
                // make overdraft session inactive
                if ((overdraftContract.getStatus() != OverdraftContractStatus.ACTIVE)
                                && overdraftContract.getMaxPrincipalLimit().compareTo(
                                                accountRetrieverResponseDto.getValue().getOverDraftLimit()) <= 0) {

                        overdraftSession.setStatus("INACTIVE");
                        overdraftSession = overdraftSessionRepository.save(overdraftSession);

                        log.info("Overdraft Session | Overdraft contract is inactive and has no outstanding balance");
                        throw new InternalErrorException(
                                        "Overdraft Session | Overdraft contract is inactive and has no outstanding balance");
                }

                EODOverdraftRecordModel accrualRecordModel = eodOverdraftRecordRepository
                                .findLastSuccessfulEODAccrual(overdraftContract.getId())
                                .stream().findFirst().orElse(null);

                /*
                 * Start accruals based on the following
                 * - Last successful EOD run date
                 * - Last successful accrual date
                 * - If not available use the loan disbursement
                 */

                LocalDate accrualStartDate = overdraftSession.getLastEodDate() != null
                                ? overdraftSession.getLastEodDate()
                                : accrualRecordModel != null ? accrualRecordModel.getAccrualDate()
                                                : overdraftSession.getDateCreated().toLocalDateTime().toLocalDate();

                // BigDecimal overdraftPrincipal = overdraftSession.getPrincipal();

                BigDecimal overdraftAccumulatedInterest = BigDecimal.ZERO;
                BigDecimal overdraftAccumulatedPenalty = BigDecimal.ZERO;

                // Getting list of all days for which accrual should be run
                // Add one to the core banking date so the list fetched is exclusive
                List<LocalDate> eodDates = CommonUtil.getDatesBetween(accrualStartDate.plusDays(1),
                                coreBankingDate.plusDays(1));

                if (eodDates.isEmpty()) {
                        return OverdraftAccrualTransactionProcessingResult.builder()
                                        .eodAlreadyRun(true)
                                        .build();
                } else if (eodDates.size() == 1) {
                        // implementations for single day accrual
                        try {
                                // retreive account details to get current overdraft balance for interest
                                // calculations
                                // TODO: What do we do when the overdraft limit is greater than overdraft
                                // principal
                                BigDecimal overdraftPrincipal = overdraftContract.getMaxPrincipalLimit()
                                                .subtract(accountRetrieverResponseDto.getValue().getOverDraftLimit());
                                BigDecimal dailyOverdraftInterest = ((overdraftContract.getInterestRate()
                                                .divide(BigDecimal.valueOf(100), DECIMAL_RESOLUTION,
                                                                RoundingMode.HALF_UP))
                                                .divide(BigDecimal.valueOf(365), DECIMAL_RESOLUTION,
                                                                RoundingMode.HALF_UP))
                                                .multiply(overdraftPrincipal);

                                overdraftAccumulatedInterest = overdraftAccumulatedInterest.add(dailyOverdraftInterest);
                                overdraftSession.setAccruedInterest(
                                                overdraftSession.getAccruedInterest().add(dailyOverdraftInterest));
                                overdraftSession.setDateUpdated(new Timestamp(System.currentTimeMillis()));
                                overdraftSession.setLastEodDate(coreBankingDate);

                                if (dailyOverdraftInterest.compareTo(BigDecimal.ZERO) > 0) {
                                        txnJournalProcessingResult = postJournalInterestAccrual(overdraftContract,
                                                        dailyOverdraftInterest, eodDates.get(0), coreBankingDate);

                                        eodMessage.append(String.format(
                                                        "\nEod Overdraft Service | Accruing Interest for %s - %s | overdraft utilization %2f | interest rate: %2f | overdraft interest %2f | day accrued for %s",
                                                        overdraftContract.getProductName(),
                                                        overdraftContract.getAccountNumber(), overdraftPrincipal,
                                                        overdraftContract.getInterestRate(), dailyOverdraftInterest,
                                                        eodDates.get(0)));

                                }

                                // Calculate penal interest if loan is overdue
                                if (overdraftSession.getDueDate().isBefore(coreBankingDate)) {

                                        BigDecimal penalInterest = ((overdraftContract.getPenalRate()
                                                        .divide(BigDecimal.valueOf(100), DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_UP))
                                                        .divide(BigDecimal.valueOf(365), DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_UP))
                                                        .multiply(overdraftPrincipal);

                                        overdraftAccumulatedPenalty = overdraftAccumulatedPenalty.add(penalInterest);
                                        overdraftSession.setPenalty(
                                                        overdraftSession.getPenalty().add(penalInterest));

                                        if (penalInterest.compareTo(BigDecimal.ZERO) > 0) {

                                                try {
                                                        postPenaltyAccrualJournal(overdraftContract, penalInterest,
                                                                        eodDates.get(0), coreBankingDate);

                                                        eodMessage.append(String.format(
                                                                        "\nEod Overdraft Service | Accruing Penalty for %s - %s | overdraft utilization .%2f | penal rate: .%2f | overdraft penalty .%2f | day accrued for %s",
                                                                        overdraftContract.getProductName(),
                                                                        overdraftContract.getAccountNumber(),
                                                                        overdraftPrincipal,
                                                                        overdraftContract.getPenalRate(),
                                                                        penalInterest, eodDates.get(0)));

                                                } catch (Exception e) {
                                                        log.error("Overdraft Session | Error posting journal for overdraft contract : "
                                                                        + e.getLocalizedMessage());

                                                }
                                        }
                                }
                        } catch (Exception e) {
                                log.error("Overdraft Session | Error fetching account details: ", e);
                                throw new InternalErrorException(
                                                " Error fetching account details: " + e.getLocalizedMessage());
                        }

                } else {
                        // implementations for multiple day accrual
                        Collections.reverse(eodDates);
                        BigDecimal closeOverdraftPrincipal = overdraftContract.getMaxPrincipalLimit()
                                        .subtract(accountRetrieverResponseDto.getValue().getOverDraftLimit());
                        for (LocalDate eodDate : eodDates) {
                                try {
                                        // calculate interest
                                        overdraftInterest = ((overdraftContract.getInterestRate()
                                                        .divide(BigDecimal.valueOf(100), DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_UP))
                                                        .divide(BigDecimal.valueOf(365), DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_UP))
                                                        .multiply(closeOverdraftPrincipal);

                                        overdraftAccumulatedInterest = overdraftAccumulatedInterest
                                                        .add(overdraftInterest);
                                        overdraftSession.setAccruedInterest(
                                                        overdraftSession.getAccruedInterest().add(overdraftInterest));
                                        overdraftSession.setDateUpdated(new Timestamp(System.currentTimeMillis()));
                                        overdraftSession.setLastEodDate(coreBankingDate);

                                        if (overdraftInterest.compareTo(BigDecimal.ZERO) > 0) {
                                                txnJournalProcessingResult = postJournalInterestAccrual(
                                                                overdraftContract,
                                                                overdraftInterest, eodDate, coreBankingDate);

                                                eodMessage.append(String.format(
                                                                "\nEod Overdraft Service | Accruing Interest for %s - %s | overdraft utilization %2f | interest rate: %2f | overdraft interest %2f | day accrued for %s",
                                                                overdraftContract.getProductName(),
                                                                overdraftContract.getAccountNumber(),
                                                                closeOverdraftPrincipal,
                                                                overdraftContract.getInterestRate(), overdraftInterest,
                                                                eodDate));

                                        }

                                        // Calculate penal interest if loan is overdue
                                        if (overdraftContract.getExpiryDate().toLocalDate().isBefore(eodDate)) {

                                                if (overdraftContract.getPenalRate() != null && overdraftContract
                                                                .getPenalRate().compareTo(BigDecimal.ZERO) > 0) {
                                                        BigDecimal penalInterest = ((overdraftContract.getPenalRate()
                                                                        .divide(BigDecimal.valueOf(100),
                                                                                        DECIMAL_RESOLUTION,
                                                                                        RoundingMode.HALF_UP))
                                                                        .divide(BigDecimal.valueOf(365),
                                                                                        DECIMAL_RESOLUTION,
                                                                                        RoundingMode.HALF_UP))
                                                                        .multiply(closeOverdraftPrincipal);

                                                        overdraftAccumulatedPenalty = overdraftAccumulatedPenalty
                                                                        .add(penalInterest);
                                                        overdraftSession.setPenalty(
                                                                        overdraftSession.getPenalty()
                                                                                        .add(penalInterest));

                                                        if (penalInterest.compareTo(BigDecimal.ZERO) > 0) {
                                                                try {
                                                                        postPenaltyAccrualJournal(overdraftContract,
                                                                                        penalInterest,
                                                                                        eodDate, coreBankingDate);

                                                                        eodMessage.append(String.format(
                                                                                        "\nEod Overdraft Service | Accruing Penalty for %s - %s | overdraft utilization %2f | penal rate: %2f | overdraft penalty %2f | day accrued for %s",
                                                                                        overdraftContract
                                                                                                        .getProductName(),
                                                                                        overdraftContract
                                                                                                        .getAccountNumber(),
                                                                                        closeOverdraftPrincipal,
                                                                                        overdraftContract
                                                                                                        .getPenalRate(),
                                                                                        penalInterest, eodDate));

                                                                } catch (Exception e) {
                                                                        log.error("Overdraft Session | Error posting journal for overdraft contract : "
                                                                                        + e.getLocalizedMessage());

                                                                }
                                                        }

                                                }

                                        }

                                        // retreive daily principal balance from cams account balance

                                        try {
                                                ResponseEntity<TransactionResponseBodyDto> dailyCrdResponse = transactionsByAccountRetrieverClient
                                                                .fetchAllTransactionsByAccountIdAndTransactionType(
                                                                                eodDate.toString(),
                                                                                eodDate.toString(),
                                                                                overdraftContract.getAccountNumber(),
                                                                                "CR");

                                                ResponseEntity<TransactionResponseBodyDto> dailyDbtResponse = transactionsByAccountRetrieverClient
                                                                .fetchAllTransactionsByAccountIdAndTransactionType(
                                                                                eodDate.toString(),
                                                                                eodDate.toString(),
                                                                                overdraftContract.getAccountNumber(),
                                                                                "DR");

                                                if (dailyCrdResponse.getStatusCode().is2xxSuccessful()
                                                                && dailyDbtResponse.getStatusCode().is2xxSuccessful()) {
                                                        BigDecimal dailyCredit = dailyCrdResponse.getBody()
                                                                        .getTransactions().stream()
                                                                        .map(TransactionResponseBodyDto.Transaction::getTransactionAmount)
                                                                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                                                        BigDecimal dailyDebit = dailyDbtResponse.getBody()
                                                                        .getTransactions().stream()
                                                                        .map(TransactionResponseBodyDto.Transaction::getTransactionAmount)
                                                                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                                                        // We're walking in reverse so need to subtract debits and add
                                                        // credits
                                                        closeOverdraftPrincipal = closeOverdraftPrincipal
                                                                        .add(dailyCredit).subtract(dailyDebit);

                                                }
                                        } catch (Exception e) {
                                                log.error("Overdraft Accual | Error fetching transaction history for day: "
                                                                + eodDate.toString(), e);
                                        }

                                } catch (Exception e) {
                                        log.error("Overdraft Session | Error fetching account details: ", e);
                                        throw new InternalErrorException(
                                                        " Error fetching account details: " + e.getLocalizedMessage());
                                }

                        }

                }

                overdraftSessionRepository.save(overdraftSession);

                return OverdraftAccrualTransactionProcessingResult.builder()
                                .interestAccrued(overdraftAccumulatedInterest)
                                .noOfDaysAccrued(eodDates.size())
                                .daysAccruedFor(eodDates)
                                .transactionProcessingResult(txnJournalProcessingResult)
                                .message(eodMessage.toString())
                                .build();

        }

        public EODLogDataDto initializeEODActivityLogging(EODRunTriggerDto eodRunTriggerDto,
                        int totalCount, String activityName) {

                EODLogDataDto eodLogDataDtoTemplate = new EODLogDataDto();

                eodLogDataDtoTemplate.setEocRunId(eodRunTriggerDto.getEocRunId());
                eodLogDataDtoTemplate.setEocRunName(eodRunTriggerDto.getEocRunName());
                eodLogDataDtoTemplate.setStageId(eodRunTriggerDto.getStageId());
                eodLogDataDtoTemplate.setStageName(eodRunTriggerDto.getStageName());
                eodLogDataDtoTemplate.setModule(eodRunTriggerDto.getModule());
                eodLogDataDtoTemplate.setImpactedDatabaseTables(
                                List.of("lm_overdraft_contract", "lm_overdraft_session", "lm_overdraft_transaction"));
                eodLogDataDtoTemplate.setBranchCode(eodRunTriggerDto.getBranchCode());
                eodLogDataDtoTemplate.setBranchName(eodRunTriggerDto.getBranchName());
                eodLogDataDtoTemplate.setTotalNumberOfStages(eodRunTriggerDto.getTotalNumberOfStages());
                eodLogDataDtoTemplate.setTotalNumberOfActivities(eodRunTriggerDto.getTotalNumberOfActivities());
                eodLogDataDtoTemplate.setLogLevel("Info");
                eodLogDataDtoTemplate.setTotalCount(totalCount);
                eodLogDataDtoTemplate.setSortCode(eodRunTriggerDto.getSortCode());
                eodLogDataDtoTemplate.setRetry(eodRunTriggerDto.isRetry());
                eodLogDataDtoTemplate.setCoreBankingDate(eodRunTriggerDto.getCoreBankingDate());

                eodLogDataDtoTemplate.setActivityId(eodRunTriggerDto.getActivityId());
                eodLogDataDtoTemplate.setActivityName(activityName);

                // Log EOD session start
                EODLogDataDto eodLogDataDto = new EODLogDataDto();

                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                eodLogDataDto.setActivityStatus("Initiated");
                eodLogDataDto.setLogMessage(String.format("Initiated %s EOD Process", activityName));
                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                // If total count is zero then flag will return false
                logEODActivity(eodLogDataDto, totalCount == 0);

                return eodLogDataDtoTemplate;

        }

        public void logEODActivity(EODLogDataDto eodLogDataDto, boolean hasActivityRunEnded) {

                try {
                        EODLogDto eodLogDto = new EODLogDto();

                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        eodLogDto.setLogData(List.of(eodLogDataDto));

                        eodActivityLoggingClient.logEODActivity(eodLogDto);

                        log.info("logging EOC accrual activity {}", eodLogDto.toString());

                        // Run notification if Activity has ended
                        if (hasActivityRunEnded) {
                                EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder()
                                                .ActivityRunId(eodLogDataDto.getEocRunId())
                                                .Status(true)
                                                .CurrentlyRunningEoCId(eodLogDataDto.getEocRunId())
                                                .CycleId(eodLogDataDto.getEocRunId())
                                                .BranchCode(eodLogDataDto.getBranchCode())
                                                .BranchName(eodLogDataDto.getBranchName())
                                                .build();
                                eoDActivityEndNotificationClient.logEODEndActivityNotification(eodEndNotificationDto);
                        }

                } catch (Exception ex) {
                        log.info("Error logging EOC accrual activity {}", ex.getMessage());
                }

        }

        private AccrualTransactionProcessingResult postJournalInterestAccrual(OverdraftContractModel overdraft,
                        BigDecimal amount, LocalDate dateAccruedFor, LocalDate coreBankingDate) throws Exception {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(overdraft.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntries(),
                                        AccountEventEnum.InterestAccrual);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Debit")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration(String.format(
                                                                        "Overdraft Interest Accrual - Loan: %s - Loan Ref: %s - For ",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber(),
                                                                        dateAccruedFor))
                                                        .debitAmount(roundBigDecimalAmount(amount))
                                                        .build();

                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration(String.format(
                                                                        "Overdraft Interest Accrual - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .creditAmount(roundBigDecimalAmount(amount))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }

                        });

                        TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY_SYSTEM)
                                        .loanContractId(overdraft.getAccountNumber())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(branchCode)
                                        .approvedByBranchCode(branchCode)
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(overdraft.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp(1))
                                        .initiatedDate(getUTCDateTimeStamp(1))
                                        .valueDate(coreBankingDate.toString())
                                        .isFuture(false)
                                        .isCrossCurrency(false)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService
                                        .postJournalEntry(transactionJournalDto);
                        log.info("Overdraft Interest Accrual | Overdraft Interest journal posted | {}", response);

                        return new AccrualTransactionProcessingResult(transactionJournalDto, response, debitEntries,
                                        creditEntries);

                } catch (Exception e) {
                        log.error("Overdraft Interest Accrual | Overdraft Interest journal  | " + amount + " ", e);
                        throw e;
                }
        }

        private void postPenaltyAccrualJournal(OverdraftContractModel overdraft, BigDecimal penalty,
                        LocalDate dayToAccrueFor, LocalDate coreBankingDate) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {

                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(overdraft.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntries(),
                                        AccountEventEnum.PenaltyAccrual);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("DEBIT")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration("Penalty Accrual - Overdraft "
                                                                        + overdraft.getProductName()
                                                                        + " - Overdraft contract "
                                                                        + overdraft.getId() + "date accrued for - "
                                                                        + dayToAccrueFor)
                                                        .debitAmount(roundBigDecimalAmount(penalty))
                                                        .build();

                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Penalty Accrual - Overdraft "
                                                                        + overdraft.getProductName()
                                                                        + " - Overdraft contract "
                                                                        + overdraft.getId() + "date accrued for - "
                                                                        + dayToAccrueFor)

                                                        .creditAmount(roundBigDecimalAmount(penalty))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY_SYSTEM)
                                        .loanContractId(overdraft.getId().toString())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode("HQ")
                                        .approvedByBranchCode("HQ")
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(overdraft.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp(1))
                                        .initiatedDate(getUTCDateTimeStamp(1))
                                        .valueDate(coreBankingDate.toString())
                                        .isFuture(false)
                                        .isCrossCurrency(false)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService
                                        .postJournalEntry(transactionJournalDto);
                        log.info("EodOverdraftService | Penalty accrual journal posted | For {} | {}", dayToAccrueFor,
                                        response);

                } catch (Exception e) {
                        log.error("EodOverdraftService | Error processing penalty accrual | For {} | {}", penalty,
                                        dayToAccrueFor, e);

                        throw e;
                }
        }

}
