//package co.peerless.seabaas.services;
//
//import co.peerless.seabaas.client.account.balances.OpeningAndCloseingBalanceClient;
//import co.peerless.seabaas.client.account.management.AccountManagementClient;
//import co.peerless.seabaas.client.account.management.ExpireOverdraftRequestDto;
//import co.peerless.seabaas.client.account.management.ExpireOverdraftResponseDto;
//import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
//import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
//import co.peerless.seabaas.client.eod.ActivityLogging.EODActivityLoggingClient;
//import co.peerless.seabaas.client.eod.EndofCycleNotification.EODActivityEndNotificationClient;
//import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
//import co.peerless.seabaas.client.transactions.TransactionsByAccountRetrieverClient;
//import co.peerless.seabaas.client.user.RetrieveAllUsersByUserIdsService;
//import co.peerless.seabaas.dto.AccountingEntryDto;
//import co.peerless.seabaas.dto.ProductResponseDto;
//import co.peerless.seabaas.dto.request.EODEndNotificationDto;
//import co.peerless.seabaas.dto.request.EODLogDataDto;
//import co.peerless.seabaas.dto.request.EODLogDto;
//import co.peerless.seabaas.dto.request.EODOverdraftLogObjectDto;
//import co.peerless.seabaas.dto.request.EODRunTriggerDto;
//import co.peerless.seabaas.dto.request.OverdraftTransactionDto;
//import co.peerless.seabaas.dto.request.TransactionJournalDto;
//import co.peerless.seabaas.dto.request.TransactionJournalDto.CreditEntries;
//import co.peerless.seabaas.dto.request.TransactionJournalDto.DebitEntries;
//import co.peerless.seabaas.dto.request.UpdateActivityRunStatusRequestDto;
//import co.peerless.seabaas.dto.response.JournalResponseStatus;
//import co.peerless.seabaas.enums.AccountEventEnum;
//import co.peerless.seabaas.enums.EODStatusEnum;
//import co.peerless.seabaas.enums.OverdraftContractStatus;
//import co.peerless.seabaas.enums.OverdraftRolloverSpecificationEnum;
//import co.peerless.seabaas.enums.OverdraftTransactionTypeEnum;
//import co.peerless.seabaas.exceptions.InternalErrorException;
//import co.peerless.seabaas.exceptions.NotFoundException;
//import co.peerless.seabaas.model.cams.ActiveTransaction;
//import co.peerless.seabaas.model.lms.EODOverdraftRecordModel;
//import co.peerless.seabaas.model.lms.OverdraftContractModel;
//import co.peerless.seabaas.model.lms.OverdraftSessionModel;
//import co.peerless.seabaas.repository.cams.AccountsRepository;
//import co.peerless.seabaas.repository.cams.ActiveTransactionRepository;
//import co.peerless.seabaas.repository.cams.CamsOverdraftBalanceRepository;
//import co.peerless.seabaas.repository.lms.EODOverdraftCapitalizationRecordRepository;
//import co.peerless.seabaas.repository.lms.EODOverdraftRecordRepository;
//import co.peerless.seabaas.repository.lms.OverdraftContractRepository;
//import co.peerless.seabaas.repository.lms.OverdraftSessionRepository;
//import co.peerless.seabaas.services.model.AccrualTransactionProcessingResult;
//import co.peerless.seabaas.services.model.OverdraftAccrualTransactionProcessingResult;
//import co.peerless.seabaas.util.CommonUtil;
//import com.fasterxml.jackson.core.JsonProcessingException;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import org.jetbrains.annotations.Nullable;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.beans.BeanUtils;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Qualifier;
//import org.springframework.core.task.AsyncTaskExecutor;
//import org.springframework.http.ResponseEntity;
//import org.springframework.stereotype.Service;
//
//import java.math.BigDecimal;
//import java.math.RoundingMode;
//import java.sql.Timestamp;
//import java.time.LocalDate;
//import java.time.LocalDateTime;
//import java.time.format.DateTimeParseException;
//import java.util.ArrayList;
//import java.util.Collections;
//import java.util.List;
//import java.util.Optional;
//import java.util.UUID;
//import java.util.concurrent.CompletableFuture;
//import java.util.stream.Collectors;
//
//import static co.peerless.seabaas.util.CommonUtil.DECIMAL_RESOLUTION;
//import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
//import static co.peerless.seabaas.util.Constants.EOC_KAFKA_TOPIC;
//import static co.peerless.seabaas.util.Constants.EOD_OVERDRAFT_ACCRUALS;
//import static co.peerless.seabaas.util.Constants.EOD_OVERDRAFT_CAPITALIZATION;
//import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
//import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY;
//import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
//import static co.peerless.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
//import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStampAt2AM;
//
///**
// * Service class responsible for handling end-of-day (EOD) overdraft operations.
// * <p>
// * This service is responsible for processing overdraft charges, updating account balances, and handling
// * other overdraft-related operations for accounts that have gone into an overdraft position at the end of
// * each business day.
// * </p>
// **/
//@Service
//public class EODOverdraftService {
//
//        private static final Logger log = LoggerFactory.getLogger(EODOverdraftService.class);
////        @Autowired
////        private LoggerUtil log;
//        private final RetrieveProductCreditFactoryDetails productDetails;
//        private final OverdraftContractRepository overdraftContractRepository;
//        private final OverdraftSessionRepository overdraftSessionRepository;
////        private final OverdraftService overdraftService;
//        private final LoanDisbursementService loanDisbursementService;
//        private final EODActivityLoggingClient eodActivityLoggingClient;
//        private final EODActivityEndNotificationClient eoDActivityEndNotificationClient;
//        private final AccountRetrieverClient accountRetrieverClient;
//        private final AccountManagementClient accountManagementClient;
//        private final ObjectMapper objectMapper;
//        private final TransactionsByAccountRetrieverClient transactionsByAccountRetrieverClient;
//        private final KafkaProducerService kafkaProducer;
//        private final EODOverdraftRecordRepository eodOverdraftRecordRepository;
//        private final OpeningAndCloseingBalanceClient openingAndCloseingBalanceClient;
//        private final EODOverdraftCapitalizationRecordRepository eodOverdraftCapitalizationRecordRepository;
//        private final CamsOverdraftBalanceRepository camsOverdraftBalanceRepository;
//        private final CommonUtil commonUtil;
//        private final String CHANNEL_ID = "EOC_001";
//        private final ActiveTransactionRepository activeTransactionRepository;
//
//        @Autowired
//        @Qualifier("eodAsyncExecutor")
//        private AsyncTaskExecutor eodAsyncExecutor;
//
//        int totalRepaymentCount = 0;
//        int totalRepaymentProcessedCount = 0;
//        int totalRepaymentSuccessCount = 0;
//        int totalRepaymentFailedCount = 0;
//        int totalRepaymentSkippedCount = 0;
//
//        private final String branchCode = "HQ";
//
//        public EODOverdraftService(RetrieveProductCreditFactoryDetails productDetails,
//                        OverdraftContractRepository overdraftContractRepository,
//                        OverdraftSessionRepository overdraftSessionRepository,
////                                   OverdraftService overdraftService,
//                        LoanDisbursementService loanDisbursementService,
//                        EODActivityLoggingClient eodActivityLoggingClient,
//                        AccountManagementClient accountManagementClient,
//                        EODActivityEndNotificationClient eoDActivityEndNotificationClient,
//                        TransactionsByAccountRetrieverClient transactionsByAccountRetrieverClient,
//                        OpeningAndCloseingBalanceClient openingAndCloseingBalanceClient,
//                        AccountRetrieverClient accountRetrieverClient, ObjectMapper objectMapper,
//                        KafkaProducerService kafkaProducer, EODOverdraftRecordRepository eodOverdraftRecordRepository,
//                        EODOverdraftCapitalizationRecordRepository eodOverdraftCapitalizationRecordRepository,
//                        CamsOverdraftBalanceRepository camsOverdraftBalanceRepository, CommonUtil commonUtil,
//                                   RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService,
//                                   AccountsRepository accountsRepository,
//                                   ActiveTransactionRepository activeTransactionRepository
//                                   ) {
//                this.productDetails = productDetails;
//                this.overdraftContractRepository = overdraftContractRepository;
//                this.overdraftSessionRepository = overdraftSessionRepository;
//                this.loanDisbursementService = loanDisbursementService;
//                this.eodActivityLoggingClient = eodActivityLoggingClient;
////                this.overdraftService = overdraftService;
//                this.accountRetrieverClient = accountRetrieverClient;
//                this.objectMapper = objectMapper;
//                this.accountManagementClient = accountManagementClient;
//                this.transactionsByAccountRetrieverClient = transactionsByAccountRetrieverClient;
//                this.eoDActivityEndNotificationClient = eoDActivityEndNotificationClient;
//                this.kafkaProducer = kafkaProducer;
//                this.eodOverdraftRecordRepository = eodOverdraftRecordRepository;
//                this.openingAndCloseingBalanceClient = openingAndCloseingBalanceClient;
//                this.eodOverdraftCapitalizationRecordRepository = eodOverdraftCapitalizationRecordRepository;
//                this.camsOverdraftBalanceRepository = camsOverdraftBalanceRepository;
//                this.commonUtil = commonUtil;
//                this.activeTransactionRepository = activeTransactionRepository;
//        }
//
//        public void overdraftEODAccrualActivities(List<OverdraftContractModel> overdraftContracts,
//                        EODRunTriggerDto eodRunTriggerDtoAccrual, Boolean isLast) {
//
//                // check for expired overdraft contracts and set to expired
//                for (OverdraftContractModel overdraftContract : overdraftContracts) {
//                        if (overdraftContract.getExpiryDate() != null && overdraftContract.getExpiryDate().isBefore(eodRunTriggerDtoAccrual.getCobDate()) && overdraftContract.getStatus() != OverdraftContractStatus.EXPIRED) {
//                                overdraftContract.setStatus(OverdraftContractStatus.EXPIRED);
//
//                                ExpireOverdraftRequestDto expireOverdraftRequestDto = ExpireOverdraftRequestDto.builder().accountNo(overdraftContract.getAccountNumber()).build();
//
//                                try {
//                                        ResponseEntity<ExpireOverdraftResponseDto> response = accountManagementClient.expireOverdraft(expireOverdraftRequestDto,
//                                                CommonUtil.prependBearerToAccessToken(CommonUtil.getCurrentUserToken()));
//                                        if (response.getStatusCode().is2xxSuccessful()){
//                                                overdraftContractRepository.save(overdraftContract);
//                                                log.info("Overdraft Expired on CAMS successfully for account number: {} ", overdraftContract.getAccountNumber());
//                                        } else{
//                                                log.error("Overdraft Expiration failed for account number: {} ", overdraftContract.getAccountNumber());
//                                        }
//
//                                } catch (Exception e){
//                                        log.error("Overdraft Expiration | Exception: ", e);
//                                }
//
//                                log.info("Overdraft Session | Overdraft contract has expired");
//                        }
//                }
//
//                if (eodRunTriggerDtoAccrual != null) {
//                        processOverdraftEODAccrualActivities(eodRunTriggerDtoAccrual, isLast);
//                }
//        }
//
//        public void overdraftEODCapitalizationActivities(List<OverdraftContractModel> overdraftContracts, EODRunTriggerDto eodRunTriggerDtoCap, Boolean isLast) {
//                if (eodRunTriggerDtoCap != null) {
//                        processOverdraftEODCapitalizationActivities(eodRunTriggerDtoCap, isLast);
//                }
//
//        }
//
//        /////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
//
//        public void processOverdraftEODCapitalizationActivities(EODRunTriggerDto eodRunTriggerDtoCap, Boolean isLast) {
//
//                List<OverdraftSessionModel> activeOverdraftSessions = overdraftSessionRepository
//                                .findAllByStatus("ACTIVE");
//
//                EODLogDataDto eodLogDataDtoTemplateCap = initializeEODActivityLogging(eodRunTriggerDtoCap,
//                                activeOverdraftSessions.size(), EOD_OVERDRAFT_CAPITALIZATION);
//
//                EODLogDataDto eodLogDataDtoCapitalization = new EODLogDataDto();
//                BeanUtils.copyProperties(eodLogDataDtoTemplateCap, eodLogDataDtoCapitalization);
//                final int[] countCap = { 0 };
//
//                // Create a list to hold all CompletableFutures
//                List<CompletableFuture<Void>> futures = new ArrayList<>();
//
//                for (OverdraftSessionModel overdraftSession : activeOverdraftSessions) {
//                        CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {
//                                boolean executorIsLast = isLast || (activeOverdraftSessions.size() - 1 == countCap[0]
//                                                && activeOverdraftSessions.size() > 1);
//                                EODOverdraftLogObjectDto eodLogObjectDtoCap = new EODOverdraftLogObjectDto();
//
//                                OverdraftContractModel overdraftContract = overdraftContractRepository
//                                                .findById(overdraftSession.getOverdraftId()).orElse(null);
//
//                                try {
//                                        if (overdraftContract == null) {
//                                                throw new NotFoundException(
//                                                                String.format("Overdraft Contract not found: %s",
//                                                                                overdraftSession.getOverdraftId()));
//                                        }
//
//                                        if (overdraftContract.getLastCapitalizationDate() != null
//                                                        && eodRunTriggerDtoCap.getCobDate()
//                                                                        .getMonth() == overdraftContract
//                                                                                        .getLastCapitalizationDate()
//                                                                                        .getMonth()) {
//                                                // skipping
//                                                eodLogDataDtoCapitalization.setLogMessage(String.format(
//                                                                "EodActivitiesService | Overdraft Capitalization | Skipping for id:%s already procssed for %s",
//                                                                overdraftContract.getAccountNumber(),
//                                                                eodRunTriggerDtoCap.getCobDate().getMonth()));
//                                        } else {
//                                                String message = overdraftCapitalisation(overdraftContract,
//                                                                eodRunTriggerDtoCap.getCobDate());
//                                                eodLogDataDtoCapitalization.setLogMessage(message);
//                                        }
//
//                                        eodLogObjectDtoCap = EODOverdraftLogObjectDto.builder()
//                                                        .accountNumber(overdraftContract.getAccountNumber())
//                                                        .contractId(overdraftContract.getId())
//                                                        .reasonForFailure(null)
//                                                        .build();
//                                        eodLogDataDtoCapitalization.setLogObjects(List.of(eodLogObjectDtoCap));
//                                        eodLogDataDtoCapitalization.setTotalSuccessful(1);
//                                        eodLogDataDtoCapitalization.setActivityStatus(EODStatusEnum.Successful.name());
//
//                                } catch (Exception e) {
//
//                                        eodLogObjectDtoCap = EODOverdraftLogObjectDto.builder()
//                                                        .accountNumber(overdraftContract.getAccountNumber())
//                                                        .contractId(overdraftContract.getId())
//                                                        .reasonForFailure(e.getMessage())
//                                                        .build();
//                                        eodLogDataDtoCapitalization.setLogObjects(List.of(eodLogObjectDtoCap));
//                                        eodLogDataDtoCapitalization.setLogMessage(String.format(
//                                                        "EodActivitiesService | Overdraft Capitalization | Failed Contract id:%s",
//                                                        e.getLocalizedMessage()));
//                                        eodLogDataDtoCapitalization.setTotalFailed(1);
//                                        eodLogDataDtoCapitalization.setActivityStatus(EODStatusEnum.Failed.name());
//
//                                } finally {
//                                        countCap[0] += 1;
//                                }
//
//                                eodLogDataDtoCapitalization.setHasActivityRunEnded(executorIsLast);
//                                eodLogDataDtoCapitalization.setActivityName(EOD_OVERDRAFT_CAPITALIZATION);
//                                eodLogDataDtoCapitalization.setTimeStamp(LocalDateTime.now());
//                                eodLogDataDtoCapitalization.setLogObjects(List.of(eodLogObjectDtoCap));
//
//                                logEODActivity(eodLogDataDtoCapitalization, executorIsLast);
//
//                                // Run notification if Activity has ended
//                                if (executorIsLast) {
//                                        EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder()
//                                                        .ActivityRunId(eodRunTriggerDtoCap.getEocRunId())
//                                                        .Status(true)
//                                                        .CurrentlyRunningEoCId(eodRunTriggerDtoCap.getEocRunId())
//                                                        .CycleId(eodRunTriggerDtoCap.getEocRunId())
//                                                        .BranchCode(eodRunTriggerDtoCap.getBranchCode())
//                                                        .BranchName(eodRunTriggerDtoCap.getBranchName())
//                                                        .build();
//                                        eoDActivityEndNotificationClient
//                                                        .logEODEndActivityNotification(eodEndNotificationDto);
//
//                                        // Send notification to Kafka
//                                        UpdateActivityRunStatusRequestDto updateActivityRunStatusRequestDto = new UpdateActivityRunStatusRequestDto();
//                                        updateActivityRunStatusRequestDto
//                                                        .setEocRunId(eodRunTriggerDtoCap.getEocRunId());
//                                        updateActivityRunStatusRequestDto
//                                                        .setActivityId(eodRunTriggerDtoCap.getActivityId());
//                                        updateActivityRunStatusRequestDto.setStatus(EODStatusEnum.Successful.name());
//                                        updateActivityRunStatusRequestDto
//                                                        .setTotalVolumesToBeProcessed(totalRepaymentCount);
//                                        updateActivityRunStatusRequestDto
//                                                        .setTotalVolumesProcessed(totalRepaymentProcessedCount);
//                                        updateActivityRunStatusRequestDto
//                                                        .setTotalVolumesFailed(totalRepaymentFailedCount);
//                                        updateActivityRunStatusRequestDto
//                                                        .setTotalVolumesSkipped(totalRepaymentSkippedCount);
//                                        updateActivityRunStatusRequestDto
//                                                        .setTotalVolumePassed(totalRepaymentSuccessCount);
//
//                                        // TODO: store count of all successful and failed activities
//
//                                        kafkaProducer.sendMessage(updateActivityRunStatusRequestDto.toString(),
//                                                        EOC_KAFKA_TOPIC);
//                                }
//
//                        });
//                        futures.add(future);
//                }
//
//                // Wait for all futures to complete
//                CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
//
//                allOf.join(); // This will block until all futures are complete
//
//                log.info("executing EOD Overdraft Capitalization | processOverdraftEODCapitalizationActivities | all overdraft capitalizations have been processed");
//
//        }
//
//        public void processOverdraftEODAccrualActivities(EODRunTriggerDto eodRunTriggerDtoAccrual, Boolean isLast) {
//
//                List<OverdraftSessionModel> activeOverdraftSessions = overdraftSessionRepository
//                                .findAllByStatusIn(List.of("ACTIVE", "INACTIVE"));
//                EODLogDataDto eodLogDataDtoTemplateAccrual = initializeEODActivityLogging(eodRunTriggerDtoAccrual,
//                                activeOverdraftSessions.size(), EOD_OVERDRAFT_ACCRUALS);
//
//                log.info("EodOverdraftService | processOverdraftEODAccrualActivities | active overdraft session count [{}]",
//                                activeOverdraftSessions.size());
//
//                EODLogDataDto eodLogDataDtoAccrual = new EODLogDataDto();
//                BeanUtils.copyProperties(eodLogDataDtoTemplateAccrual, eodLogDataDtoAccrual);
//                final int[] count = { 0 };
//
//                // Create a list to hold all CompletableFutures
//                List<CompletableFuture<Void>> futures = new ArrayList<>();
//
//                for (OverdraftSessionModel overdraftSession : activeOverdraftSessions) {
//                        CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {
//
//                                OverdraftSessionModel overdraftSessionModel = overdraftSession;
//
//                                boolean executorIsLast = isLast || (activeOverdraftSessions.size() - 1 == count[0]
//                                                && activeOverdraftSessions.size() > 1);
//                                EODOverdraftLogObjectDto eodLogObjectDto = new EODOverdraftLogObjectDto();
//
//                                log.info("EodOverdraftService | updateOverdraftTenorExpiryStateBasedOnRolloverSpecification | overdraft session {}", overdraftSession);
//
//                                overdraftSessionModel = updateOverdraftTenorExpiryStateBasedOnRolloverSpecification(
//                                                overdraftSessionModel, eodLogDataDtoAccrual.getCobDate());
//
//                                log.info("EodOverdraftService | result of updateOverdraftTenorExpiryStateBasedOnRolloverSpecification | overdraft session {}", overdraftSession);
//
//                                OverdraftContractModel overdraftContract = overdraftContractRepository
//                                                .findById(overdraftSessionModel.getOverdraftId()).orElse(null);
//
//                                try {
//                                        log.info("EodOverdraftService | processOverdraftEODAccrualActivities | started overdraft accrual processing for overdraft contract {}",
//                                                        overdraftSession.getOverdraftId());
//
//                                        if (overdraftContract == null) {
//                                                throw new NotFoundException(String.format(
//                                                                "Overdraft Contract not found: %s",
//                                                                overdraftSessionModel.getOverdraftId()));
//                                        }
//
//                                        OverdraftAccrualTransactionProcessingResult result = overdraftInterestAccrual(
//                                                        overdraftSessionModel, overdraftContract,
//                                                        eodLogDataDtoAccrual.getCobDate());
//
//                                        AccrualTransactionProcessingResult txnResult = result
//                                                        .getTransactionProcessingResult();
//                                        BigDecimal calculatedInterest = result.getInterestAccrued();
//                                        String successMessageLog = result.getMessage();
//
//                                        if (!result.isEodAlreadyRun()) {
//
//                                                log.info("EodOverdraftService | overdraft session is not ran {}", result);
//
//                                                eodLogObjectDto = EODOverdraftLogObjectDto.builder()
//                                                                .accountNumber(overdraftContract.getAccountNumber())
//                                                                .contractId(overdraftSessionModel.getOverdraftId())
//                                                                .calculatedInterest(calculatedInterest)
//                                                                .interestAccrualLedgerCode(txnResult != null
//                                                                                ? txnResult
//                                                                                                .getDebitEntries()
//                                                                                                .stream()
//                                                                                                .map(DebitEntries::getDebitAccountNumber)
//                                                                                                .collect(Collectors
//                                                                                                                .joining(", "))
//                                                                                : "")
//                                                                .build();
//
//                                                EODOverdraftRecordModel eodOverdraftRecordmodel = new EODOverdraftRecordModel();
//                                                eodOverdraftRecordmodel
//                                                                .setOverdraftContractId(overdraftContract.getId());
//                                                eodOverdraftRecordmodel.setAccrualDate(
//                                                                eodLogDataDtoAccrual.getCobDate());
//                                                eodOverdraftRecordmodel.setAmount(calculatedInterest);
//                                                eodOverdraftRecordmodel.setStatus(EODStatusEnum.Successful);
//                                                eodOverdraftRecordmodel.setDescription(successMessageLog);
//
//                                                eodOverdraftRecordRepository.save(eodOverdraftRecordmodel);
//                                        } else {
//                                                log.info("EodOverdraftService | overdraft session is already ran {}", result);
//                                                eodLogObjectDto = EODOverdraftLogObjectDto.builder()
//                                                                .accountNumber(overdraftContract.getAccountNumber())
//                                                                .contractId(overdraftSessionModel.getOverdraftId())
//                                                                .build();
//
//                                                successMessageLog = "EodActivitiesService | Overdraft accrual | Skipping overdraft accrual already processed successfully";
//                                        }
//
//                                        eodLogDataDtoAccrual.setLogObjects(List.of(eodLogObjectDto));
//                                        eodLogDataDtoAccrual.setLogMessage(successMessageLog);
//                                        eodLogDataDtoAccrual.setTotalSuccessful(1);
//                                        eodLogDataDtoAccrual.setActivityStatus(EODStatusEnum.Successful.name());
//
//                                } catch (Exception e) {
//
//                                        log.error("EODOverdraftService | processOverdraftEODAccrualActivities | processing overdraft accrual: "
//                                                        + CommonUtil.getStackTraceAsString(e, 200));
//
//                                        eodLogObjectDto = EODOverdraftLogObjectDto.builder()
//                                                        .accountNumber(overdraftContract != null
//                                                                        ? overdraftContract.getAccountNumber()
//                                                                        : "")
//                                                        .contractId(overdraftSessionModel.getOverdraftId())
//                                                        .reasonForFailure(e.getMessage())
//                                                        .build();
//                                        eodLogDataDtoAccrual.setLogObjects(List.of(eodLogObjectDto));
//                                        eodLogDataDtoAccrual.setLogMessage(String.format(
//                                                        "EodActivitiesService | Overdraft accrual | Failed Contract id:%s",
//                                                        CommonUtil.getStackTraceAsString(e, 4)));
//                                        eodLogDataDtoAccrual.setTotalFailed(1);
//                                        eodLogDataDtoAccrual.setActivityStatus(EODStatusEnum.Failed.name());
//
//                                        EODOverdraftRecordModel eodOverdraftRecordmodel = new EODOverdraftRecordModel();
//                                        eodOverdraftRecordmodel
//                                                        .setOverdraftContractId(overdraftSessionModel.getOverdraftId());
//                                        eodOverdraftRecordmodel
//                                                        .setAccrualDate(eodLogDataDtoAccrual.getCobDate());
//                                        eodOverdraftRecordmodel.setAmount(BigDecimal.ZERO);
//                                        eodOverdraftRecordmodel.setStatus(EODStatusEnum.Failed);
//                                        eodOverdraftRecordmodel.setDescription(e.getLocalizedMessage());
//
//                                        eodOverdraftRecordRepository.save(eodOverdraftRecordmodel);
//                                } finally {
//                                        count[0] += 1;
//
//                                        eodLogDataDtoAccrual.setHasActivityRunEnded(executorIsLast);
//                                        eodLogDataDtoAccrual.setActivityName(EOD_OVERDRAFT_ACCRUALS);
//                                        eodLogDataDtoAccrual.setTimeStamp(LocalDateTime.now());
//                                        eodLogDataDtoAccrual.setLogObjects(List.of(eodLogObjectDto));
//
//                                        logEODActivity(eodLogDataDtoAccrual, executorIsLast);
//                                }
//
//                                // Run notification if Activity has ended
//                                if (executorIsLast) {
//                                        try {
//                                                EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto
//                                                                .builder()
//                                                                .ActivityRunId(eodRunTriggerDtoAccrual.getEocRunId())
//                                                                .Status(true)
//                                                                .CurrentlyRunningEoCId(
//                                                                                eodRunTriggerDtoAccrual.getEocRunId())
//                                                                .CycleId(eodRunTriggerDtoAccrual.getEocRunId())
//                                                                .BranchCode(eodRunTriggerDtoAccrual.getBranchCode())
//                                                                .BranchName(eodRunTriggerDtoAccrual.getBranchName())
//                                                                .build();
//                                                eoDActivityEndNotificationClient
//                                                                .logEODEndActivityNotification(eodEndNotificationDto);
//                                        } catch (Exception ex) {
//                                                log.error("EODOverdraftService | error logging EOD end Notification : "
//                                                                + CommonUtil.getStackTraceAsString(ex, 4));
//
//                                        }
//                                }
//                        });
//                        future.exceptionally(ex -> {
//                                ex.printStackTrace();
//                                log.error("Handled exception", ex.getMessage());
//                                return null;
//                        });
//                        futures.add(future);
//                }
//
//                // Wait for all futures to complete
//                CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
//
//                allOf.join(); // This will block until all futures are complete
//
//                log.info("executing EOD Overdraft AccrualService | processOverdraftEODAccrualActivities | all overdraft accruals have been processed");
//
//        }
//
//        private OverdraftSessionModel updateOverdraftTenorExpiryStateBasedOnRolloverSpecification(
//                        OverdraftSessionModel overdraftSession, LocalDate cobDate) {
//
//                try {
//
//                        log.info("EodOverdraftService | processOverdraftEODAccrualActivities | started rollover execution for overdraft contract {}",
//                                        overdraftSession.getOverdraftId());
//
//                        OverdraftContractModel overdraftContract = overdraftContractRepository
//                                        .findById(overdraftSession.getOverdraftId()).orElse(null);
//
//                        log.info("EodOverdraftService | processOverdraftEODAccrualActivities | retrieved overdraft contract {}", overdraftContract);
//
//                        // Overdraft contract not found by overdraft id
//                        if (overdraftContract == null) {
//                                throw new NotFoundException(String.format("Overdraft Contract not found: %s",
//                                                overdraftSession.getOverdraftId()));
//                        }
//
//
//                        // check for overdraft tenor expiry and deal based on the rollover specification
//                        if (overdraftSession.getDueDate() != null
//                                        && overdraftSession.getDueDate().isBefore(cobDate)) {
//                                // OverdraftContractModel overdraftContract = overdraftContractRepository
//                                // .getReferenceById(overdraftSession.getOverdraftId());
//
//                                log.info("EodOverdraftService | processOverdraftEODAccrualActivities | overdraftSession is before cobDate {}", overdraftSession.getDueDate());
//
//                                if (overdraftContract.getOverdraftRolloverSpecification()
//                                                .equals(OverdraftRolloverSpecificationEnum.AUTOMATIC)) {
//
//                                        // expire old session and create new session
//                                        overdraftSession.setStatus("EXPIRED");
//                                        overdraftSession = overdraftSessionRepository.save(overdraftSession);
//
//                                        OverdraftSessionModel newOverdraftSessionModel = new OverdraftSessionModel();
//                                        newOverdraftSessionModel.setOverdraftId(overdraftContract.getId());
//                                        newOverdraftSessionModel.setPrincipal(overdraftSession.getPrincipal());
//                                        newOverdraftSessionModel
//                                                        .setAccruedInterest(
//                                                                        overdraftSession.getAccruedInterest());
//                                        newOverdraftSessionModel.setPenalty(overdraftSession.getPenalty());
//                                        newOverdraftSessionModel
//                                                        .setTaxesAndCharges(
//                                                                        overdraftSession.getTaxesAndCharges());
//                                        BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(
//                                                        overdraftContract.getDueDateDurationValue(),
//                                                        overdraftContract.getDueDateDuration());
//                                        newOverdraftSessionModel
//                                                        .setDueDate(cobDate
//                                                                        .plusDays(dayDiff.longValue()));
//                                        newOverdraftSessionModel.setStatus("ACTIVE");
//                                        newOverdraftSessionModel
//                                                        .setDateCreated(new Timestamp(
//                                                                        System.currentTimeMillis()));
//                                        newOverdraftSessionModel.setLastEodDate(cobDate);
//                                        overdraftSession = overdraftSessionRepository.save(newOverdraftSessionModel);
//
//                                        log.info("overdraft Tenure expiry | Automatic roll-over |expire old Overdraft contract and create new contract");
//
//                                } else if (overdraftContract.getOverdraftRolloverSpecification()
//                                                .equals(OverdraftRolloverSpecificationEnum.MANUAL)) {
//
//                                        // set overdraft contract status to closed so it doesn't show as active in the UI
//                                        overdraftContract.setStatus(OverdraftContractStatus.CLOSED);
//                                        overdraftContract = overdraftContractRepository.save(overdraftContract);
//
//                                        try {
//
//                                                // Leave session active but prevent customer from making
//                                                // further
//                                                // withdrawals
//                                                ExpireOverdraftRequestDto expireOverdraftRequestDto = ExpireOverdraftRequestDto
//                                                        .builder()
//                                                        .accountNo(overdraftContract.getAccountNumber())
//                                                        .build();
//
//                                                // token = CommonUtil.prependBearerToAccessToken(token);
//                                                log.info("Overdraft Create | Account Update Request: {}",
//                                                        objectMapper.writeValueAsString(
//                                                                expireOverdraftRequestDto));
//                                                ResponseEntity<ExpireOverdraftResponseDto> response = accountManagementClient
//                                                        .expireOverdraft(expireOverdraftRequestDto,
//                                                                CommonUtil.prependBearerToAccessToken(
//                                                                        CommonUtil.getCurrentUserToken()));
//
//                                                log.info("Overdraft Tenure expiry | Account Update Response: {}",
//                                                        objectMapper.writeValueAsString(
//                                                                response));
//
//                                        } catch (Exception e) {
//                                                log.error("Overdraft Tenure expiry  | Error updating account overdraft limit:"
//                                                        + e);
//                                        }
//
//                                } else if (overdraftContract.getOverdraftRolloverSpecification()
//                                                .equals(OverdraftRolloverSpecificationEnum.CREDIT_SWING)) {
//
//                                        List<ActiveTransaction> transactions = fetchAllTransactionsByDateRangeAndAccountNo(
//                                                                        overdraftContract.getAccountNumber(),
//                                                                        overdraftSession.getDateCreated()
//                                                                                        .toString(),
//                                                                        overdraftSession.getDueDate()
//                                                                                        .toString(),
//                                                                        null);
//
//                                        final Boolean[] hasPostiveBalance = { false };
//                                        if (!transactions.isEmpty()) {
//                                                for (ActiveTransaction transaction : transactions) {
//                                                        if (transaction.getClearedBalanceAfterTran() != null &&
//                                                                transaction.getClearedBalanceAfterTran().compareTo(BigDecimal.ZERO) > 0) {
//                                                                hasPostiveBalance[0] = true;
//                                                                break;
//                                                        }
//                                                }
//
//                                        }
//
//                                        if (hasPostiveBalance[0]) {
//                                                // expire old session
//                                                overdraftSession.setStatus("EXPIRED");
//                                                overdraftSession = overdraftSessionRepository.save(overdraftSession);
//
//
//                                                // create new overdraft session
//                                                OverdraftSessionModel newOverdraftSessionModel = new OverdraftSessionModel();
//                                                newOverdraftSessionModel
//                                                                .setOverdraftId(overdraftContract.getId());
//                                                newOverdraftSessionModel
//                                                                .setPrincipal(overdraftSession.getPrincipal());
//                                                newOverdraftSessionModel
//                                                                .setAccruedInterest(
//                                                                                overdraftSession.getAccruedInterest());
//                                                newOverdraftSessionModel
//                                                                .setPenalty(overdraftSession.getPenalty());
//                                                newOverdraftSessionModel
//                                                                .setTaxesAndCharges(
//                                                                                overdraftSession.getTaxesAndCharges());
//                                                BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(
//                                                                overdraftContract.getDueDateDurationValue(),
//                                                                overdraftContract.getDueDateDuration());
//                                                newOverdraftSessionModel
//                                                                .setDueDate(cobDate
//                                                                                .plusDays(dayDiff.longValue()));
//                                                newOverdraftSessionModel.setStatus("ACTIVE");
//                                                newOverdraftSessionModel
//                                                                .setDateCreated(new Timestamp(
//                                                                                System.currentTimeMillis()));
//                                                newOverdraftSessionModel.setLastEodDate(cobDate);
//
//                                                overdraftSession = overdraftSessionRepository
//                                                                .save(newOverdraftSessionModel);
//                                        } else {
//
//                                                // set overdraft contract status to closed so it doesn't show as active in the UI
//                                                overdraftContract.setStatus(OverdraftContractStatus.CLOSED);
//                                                overdraftContract = overdraftContractRepository.save(overdraftContract);
//
//                                                // update account overdraft limit to zero to prevent further withdrawals
//                                                ExpireOverdraftRequestDto expireOverdraftRequestDto = ExpireOverdraftRequestDto
//                                                                .builder()
//                                                                .accountNo(overdraftContract.getAccountNumber())
//                                                                .build();
//
//                                                // token = CommonUtil.prependBearerToAccessToken(token);
//                                                log.info("Overdraft Create | Account Update Request: {}",
//                                                                objectMapper.writeValueAsString(
//                                                                                expireOverdraftRequestDto));
//                                                ResponseEntity<ExpireOverdraftResponseDto> response2 = accountManagementClient
//                                                                .expireOverdraft(expireOverdraftRequestDto,
//                                                                                CommonUtil.prependBearerToAccessToken(
//                                                                                                CommonUtil.getCurrentUserToken()));
//
//                                                log.info("Overdraft Tenure expiry | Account Update Response: {}",
//                                                                objectMapper.writeValueAsString(
//                                                                                response2));
//
//                                        }
//
//                                }
//
//                        } else {
//                                log.info("EodOverdraftService | processOverdraftEODAccrualActivities | overdraft session due date is not due for review {}",
//                                                overdraftSession.getId().toString());
//                        }
//                } catch (Exception e) {
//                        log.error("EODOverdraftService | processOverdraftEODAccrualActivities | Error executing roll over specification: "
//                                        + CommonUtil.getStackTraceAsString(e, 4));
//
//                }
//
//                return overdraftSession;
//        }
//
//        /////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
//
//        public String overdraftCapitalisation(OverdraftContractModel overdraftContractModel, LocalDate cobDate)
//                        throws JsonProcessingException {
//                String token = CommonUtil.getCurrentUserToken();
//
//                // get active overdraft session
//                Optional<OverdraftSessionModel> activeOverdraftSession = overdraftSessionRepository
//                                .findTop1ByOverdraftIdAndStatusOrderByDateCreatedDesc(overdraftContractModel.getId(),
//                                                OverdraftContractStatus.ACTIVE.name());
//
//                if (activeOverdraftSession.isPresent()) {
//                        OverdraftSessionModel thisActiveSession = activeOverdraftSession.get();
//
//                        BigDecimal interestToCapitalize = thisActiveSession.getAccruedInterest()
//                                        .add(thisActiveSession.getPenalty() != null ? thisActiveSession.getPenalty() : BigDecimal.ZERO);
//                        // .add(thisActiveSession.getTaxesAndCharges());
//
//                        OverdraftTransactionDto newOverdraftTransaction = new OverdraftTransactionDto();
//                        newOverdraftTransaction.setAccountNumber(overdraftContractModel.getAccountNumber());
//                        newOverdraftTransaction.setAmount(interestToCapitalize);
//                        newOverdraftTransaction.setCustomerId(overdraftContractModel.getCustomerId());
//                        newOverdraftTransaction.setNarration(String.format("End of Month Capitalization - Overdraft Contract %s", overdraftContractModel.getId().toString()));
//                        newOverdraftTransaction.setTransactionType(OverdraftTransactionTypeEnum.Capitalization);
//                        newOverdraftTransaction.setTransactionId(java.util.UUID.randomUUID().toString());
//
////                        overdraftService.registerOverdraftTransaction(newOverdraftTransaction);
//
//                        // customer's account for interest and penalty...
////                        overdraftService.collectOverdraftCapitalization(overdraftContractModel, thisActiveSession,
////                                        cobDate);
//
//                        overdraftContractModel.setLastCapitalizationDate(cobDate);
//                        overdraftContractRepository.save(overdraftContractModel);
//
//                        return String.format(
//                                        "Overdraft Capitialization for - %s - contract on - %s: Capitalized interest .%2f - Month: %s",
//                                        overdraftContractModel.getProductName(),
//                                        overdraftContractModel.getAccountNumber(), interestToCapitalize,
//                                        cobDate.getMonth());
//
//                } else {
//                        throw new NotFoundException("No active overdraft session found for this contract");
//                }
//
//        }
//
//        public OverdraftAccrualTransactionProcessingResult overdraftInterestAccrual(
//                        OverdraftSessionModel overdraftSession, OverdraftContractModel overdraftContract,
//                        LocalDate cobDate) {
//
//                AccrualTransactionProcessingResult txnJournalProcessingResult = null;
//
//                BigDecimal overdraftInterest;
//
//                StringBuilder eodMessage = new StringBuilder();
//
//            try {
//                AccountRetrieverResponseDto accountRetrieverResponseDto = commonUtil
//                                .fetchAccountDetails(overdraftContract.getAccountNumber());
//
//                // check if overdraft contract is inactive and has no outstanding balance then
//                // make overdraft session inactive
//
////                BigDecimal currentOverDraftBalance = overdraftService.getAccountOverdraftBalance(overdraftContract.getAccountNumber());
//
//                if (CommonUtil.bigDecimalFuzzyCompare(currentOverDraftBalance, BigDecimal.ZERO, BigDecimal.valueOf(0.01)) == 0) {
//
//                        //We should no longer have an inactive overdraft state
//                        //overdraftSession.setStatus("INACTIVE");
//                        //overdraftSessionRepository.save(overdraftSession);
//
//                        log.info("Overdraft Session | Overdraft contract is inactive or has no outstanding balance");
//                        return OverdraftAccrualTransactionProcessingResult.builder()
//                                .eodAlreadyRun(true)
//                                .message("Overdraft contract is inactive or has no outstanding balance")
//                                .build();
//
//                } else if(CommonUtil.bigDecimalFuzzyCompare(currentOverDraftBalance, BigDecimal.ZERO, BigDecimal.valueOf(0.01)) > 0 &&
//                                "INACTIVE".equals(overdraftSession.getStatus())) {
//                        //Update all overdraft sessions with overdraft balance to active if there is an overdraft balance
//                        overdraftSession.setStatus("ACTIVE");
//                }
//
//                EODOverdraftRecordModel accrualRecordModel = eodOverdraftRecordRepository
//                                .findLastSuccessfulEODAccrual(overdraftContract.getId())
//                                .stream().findFirst().orElse(null);
//
//                /*
//                 * Start accruals based on the following
//                 * - Last successful EOD run date
//                 * - Last successful accrual date
//                 * - If not available use the loan disbursement
//                 */
//
//                LocalDate lastSuccessfulAccrualDate = overdraftSession.getLastEodDate() != null
//                                ? overdraftSession.getLastEodDate()
//                                : accrualRecordModel != null ? accrualRecordModel.getAccrualDate()
//                                                : overdraftSession.getDateCreated().toLocalDateTime().toLocalDate();
//
//                // BigDecimal overdraftPrincipal = overdraftSession.getPrincipal();
//
//                BigDecimal overdraftAccumulatedInterest = BigDecimal.ZERO;
//                BigDecimal overdraftAccumulatedPenalty = BigDecimal.ZERO;
//
//                // Getting list of all days for which accrual should be run
//                // Add one to the core banking date so the list fetched is exclusive
//                // Also we don't want to accrue again for an already successful accrual date
//                log.info("lastSuccessfulAccrualDate.plusDays(1): "+lastSuccessfulAccrualDate != null ?
//                        lastSuccessfulAccrualDate.plusDays(1).toString() : null);
//                log.info("cobDate.plusDays(1) :"+cobDate != null ? cobDate.plusDays(1).toString() : null);
//                List<LocalDate> eodDates = CommonUtil.getDatesBetween(lastSuccessfulAccrualDate.plusDays(1),
//                        cobDate.plusDays(1));
//
//                if (eodDates.isEmpty()) {
//                        return OverdraftAccrualTransactionProcessingResult.builder()
//                                        .eodAlreadyRun(true)
//                                        .build();
//
//                //We only want to apply this logic is the eodDate being processed is the same as the core-banking date
//                } else if (eodDates.size() == 1 && eodDates.get(0).equals(cobDate) && cobDate.equals(LocalDate.now())) {
//
//                        // implementations for single day accrual
//                        try {
//                                // retreive account details to get current overdraft balance for interest
//                                // calculations
//                                // TODO: What do we do when the overdraft limit is greater than overdraft
//
//                                BigDecimal dailyOverdraftInterest = ((overdraftContract.getInterestRate()
//                                                .divide(BigDecimal.valueOf(100), DECIMAL_RESOLUTION,
//                                                                RoundingMode.HALF_UP))
//                                                .divide(BigDecimal.valueOf(365), DECIMAL_RESOLUTION,
//                                                                RoundingMode.HALF_UP))
//                                                .multiply(currentOverDraftBalance);
//
//                                overdraftAccumulatedInterest = overdraftAccumulatedInterest.add(dailyOverdraftInterest);
//                                overdraftSession.setAccruedInterest(
//                                                overdraftSession.getAccruedInterest().add(dailyOverdraftInterest));
//                                overdraftSession.setDateUpdated(new Timestamp(System.currentTimeMillis()));
//                                overdraftSession.setLastEodDate(cobDate);
//
//                                if (dailyOverdraftInterest.compareTo(BigDecimal.ZERO) > 0) {
//                                        txnJournalProcessingResult = postJournalInterestAccrual(overdraftContract,
//                                                        dailyOverdraftInterest, eodDates, cobDate);
//
//                                        eodMessage.append(String.format(
//                                                        "\nEod Overdraft Service | Accruing Interest for %s - %s | overdraft utilization %2f | interest rate: %2f | overdraft interest %2f | day accrued for %s",
//                                                        overdraftContract.getProductName(),
//                                                        overdraftContract.getAccountNumber(), currentOverDraftBalance,
//                                                        overdraftContract.getInterestRate(), dailyOverdraftInterest,
//                                                        eodDates.get(0)));
//
//                                }
//
//                                BigDecimal penaltyOverdraftPrincipal = currentOverDraftBalance.subtract(accountRetrieverResponseDto.getValue().getOverDraftLimit());
//
//                                // Apply penalty if the overdraft is overdue or on the principal excess beyond the overdraft limit
//                                if (eodDates.get(0).isAfter(overdraftSession.getDueDate()) || penaltyOverdraftPrincipal.compareTo(BigDecimal.ZERO) > 0) {
//
//                                        BigDecimal penalInterest = ((overdraftContract.getPenalRate()
//                                                        .divide(BigDecimal.valueOf(100), DECIMAL_RESOLUTION,
//                                                                        RoundingMode.HALF_UP))
//                                                        .divide(BigDecimal.valueOf(365), DECIMAL_RESOLUTION,
//                                                                        RoundingMode.HALF_UP))
//                                                        .multiply(penaltyOverdraftPrincipal);
//
//                                        overdraftSession.setPenalty(
//                                                        overdraftSession.getPenalty().add(penalInterest));
//
//                                        if (penalInterest.compareTo(BigDecimal.ZERO) > 0) {
//
//                                                try {
//                                                        postPenaltyAccrualJournal(overdraftContract, penalInterest,
//                                                                        eodDates, cobDate);
//
//                                                        eodMessage.append(String.format(
//                                                                        "\nEod Overdraft Service | Accruing Penalty for %s - %s | overdraft utilization for penalty accrual .%2f | penal rate: .%2f | overdraft penalty .%2f | day accrued for %s",
//                                                                        overdraftContract.getProductName(),
//                                                                        overdraftContract.getAccountNumber(),
//                                                                        penaltyOverdraftPrincipal,
//                                                                        overdraftContract.getPenalRate(),
//                                                                        penalInterest, eodDates.get(0)));
//
//                                                } catch (Exception e) {
//                                                        log.error("Overdraft Session | Error posting journal for overdraft contract : "
//                                                                        + e.getLocalizedMessage());
//
//                                                }
//                                        }
//                                }
//                        } catch (Exception e) {
//                                log.error("Overdraft Session | Error fetching account details: ", e);
//                                throw new InternalErrorException(
//                                                " Error fetching account details: " + e.getLocalizedMessage());
//                        }
//
//                } else {
//                        try {
//                        // implementations for multiple day accrual
//                        Collections.reverse(eodDates);
//                        BigDecimal closingOverdraftBalance = currentOverDraftBalance;
//
//                        //If corebanking run date is not today, then we need to walk back and obtain the closing balance on that day
//                        if(!cobDate.equals(LocalDate.now())) {
//                                closingOverdraftBalance = calculatedOverdraftClosingBalanceForDate(overdraftContract,  cobDate, LocalDate.now(), closingOverdraftBalance);
//                        }
//
//                        for (LocalDate eodDate : eodDates) {
//
//                                // calculate interest
//                                overdraftInterest = ((overdraftContract.getInterestRate()
//                                                .divide(BigDecimal.valueOf(100), DECIMAL_RESOLUTION,
//                                                                RoundingMode.HALF_UP))
//                                                .divide(BigDecimal.valueOf(365), DECIMAL_RESOLUTION,
//                                                                RoundingMode.HALF_UP))
//                                                .multiply(closingOverdraftBalance);
//
//                                overdraftAccumulatedInterest = overdraftAccumulatedInterest
//                                                .add(overdraftInterest);
//                                overdraftSession.setAccruedInterest(
//                                                overdraftSession.getAccruedInterest().add(overdraftInterest));
//                                overdraftSession.setDateUpdated(new Timestamp(System.currentTimeMillis()));
//                                overdraftSession.setLastEodDate(cobDate);
//
//                                if (overdraftInterest.compareTo(BigDecimal.ZERO) > 0) {
//
//                                        eodMessage.append(String.format(
//                                                        "\nEod Overdraft Service | Accruing Interest for %s - %s | overdraft utilization %2f | interest rate: %2f | overdraft interest %2f | day accrued for %s",
//                                                        overdraftContract.getProductName(),
//                                                        overdraftContract.getAccountNumber(),
//                                                        closingOverdraftBalance,
//                                                        overdraftContract.getInterestRate(), overdraftInterest,
//                                                        eodDate));
//
//
//                                }
//
//                                BigDecimal penaltyOverdraftPrincipal = closingOverdraftBalance.subtract(accountRetrieverResponseDto.getValue().getOverDraftLimit());
//
//                                log.info("eodDate: {}, dueDate: {}", eodDate, overdraftSession.getDueDate());
//
//                                // Calculate penal interest if loan is overdue
//                                if (eodDate != null && overdraftSession.getDueDate() != null && (eodDate.isAfter(overdraftSession.getDueDate()) || penaltyOverdraftPrincipal.compareTo(BigDecimal.ZERO) > 0)) {
//                                //if (eodDate.isAfter(overdraftContract.getExpiryDate())) {
//
//                                        if (overdraftContract.getPenalRate() != null && overdraftContract
//                                                        .getPenalRate().compareTo(BigDecimal.ZERO) > 0) {
//                                                BigDecimal penalInterest = ((overdraftContract.getPenalRate()
//                                                                .divide(BigDecimal.valueOf(100),
//                                                                                DECIMAL_RESOLUTION,
//                                                                                RoundingMode.HALF_UP))
//                                                                .divide(BigDecimal.valueOf(365),
//                                                                                DECIMAL_RESOLUTION,
//                                                                                RoundingMode.HALF_UP))
//                                                                .multiply(penaltyOverdraftPrincipal);
//
//                                                overdraftAccumulatedPenalty = overdraftAccumulatedPenalty
//                                                                .add(penalInterest);
//                                                overdraftSession.setPenalty(
//                                                                overdraftSession.getPenalty()
//                                                                                .add(penalInterest));
//
//                                                if (penalInterest.compareTo(BigDecimal.ZERO) > 0) {
//                                                        try {
//
//                                                                eodMessage.append(String.format(
//                                                                                "\nEod Overdraft Service | Accruing Penalty for %s - %s | overdraft utilization %2f | penal rate: %2f | overdraft penalty %2f | day accrued for %s",
//                                                                                overdraftContract
//                                                                                                .getProductName(),
//                                                                                overdraftContract
//                                                                                                .getAccountNumber(),
//                                                                                closingOverdraftBalance,
//                                                                                overdraftContract
//                                                                                                .getPenalRate(),
//                                                                                penalInterest, eodDate));
//
//                                                        } catch (Exception e) {
//                                                                log.error("Overdraft Session | Error posting journal for overdraft contract : "
//                                                                                + e.getLocalizedMessage());
//
//                                                        }
//                                                }
//
//                                        }
//
//                                }
//
//
//                                closingOverdraftBalance = calculatedOverdraftClosingBalanceForDate(overdraftContract, eodDate, eodDate, closingOverdraftBalance);
//
//                        }
//
//                                if(overdraftAccumulatedInterest.compareTo(BigDecimal.ZERO) > 0) {
//                                        txnJournalProcessingResult = postJournalInterestAccrual(
//                                                overdraftContract,
//                                                overdraftAccumulatedInterest, eodDates, cobDate);
//                                }
//
//                                if (overdraftAccumulatedPenalty.compareTo(BigDecimal.ZERO) > 0) {
//                                        postPenaltyAccrualJournal(overdraftContract,
//                                                overdraftAccumulatedPenalty,
//                                                eodDates, cobDate);
//                                }
//                        } catch (Exception e) {
//                                log.error("Overdraft Session | Error processing overdraft contract accruals: ", e);
//                                throw new InternalErrorException(
//                                        " Error processing overdraft contract accruals: " + e.getLocalizedMessage());
//                        }
//
//                }
//                //We always have to update the current overdraft balance... for each EOC run
//                overdraftSession.setPrincipal(currentOverDraftBalance);
//                overdraftSessionRepository.save(overdraftSession);
//
//                return OverdraftAccrualTransactionProcessingResult.builder()
//                                .interestAccrued(overdraftAccumulatedInterest)
//                                .noOfDaysAccrued(eodDates.size())
//                                .daysAccruedFor(eodDates)
//                                .transactionProcessingResult(txnJournalProcessingResult)
//                                .message(eodMessage.toString())
//                                .build();
//            } catch (Exception e) {
//                log.error("OverdraftInterestAccrual method exception: "+e);
//            }
//            return null;
//        }
//
//        @Nullable
//        private BigDecimal calculatedOverdraftClosingBalanceForDate(OverdraftContractModel overdraftContract, LocalDate startDate, LocalDate endDate, BigDecimal closingOverdraftBalance) {
//                try {
//                        List<ActiveTransaction> dailyCrdTransactions = fetchAllTransactionsByDateRangeAndAccountNo(
//                                overdraftContract.getAccountNumber(),
//                                startDate.toString(),
//                                endDate.toString(),
//                                "CR");
//
//                        List<ActiveTransaction> dailyDbtTransactions = fetchAllTransactionsByDateRangeAndAccountNo(
//                                overdraftContract.getAccountNumber(),
//                                startDate.toString(),
//                                endDate.toString(),
//                                "DR");
//
//                                if (!dailyCrdTransactions.isEmpty()
//                                                && !dailyDbtTransactions.isEmpty()) {
//                                        BigDecimal dailyCredit = dailyCrdTransactions.stream()
//                                                .map(txn -> Optional.ofNullable(txn.getTransactionAmount()).orElse(BigDecimal.ZERO))
//                                                .reduce(BigDecimal.ZERO, BigDecimal::add);
//
//                                        BigDecimal dailyDebit = dailyDbtTransactions.stream()
//                                                .map(txn -> Optional.ofNullable(txn.getTransactionAmount()).orElse(BigDecimal.ZERO))
//                                                .reduce(BigDecimal.ZERO, BigDecimal::add);
//
//                                        // We're walking in reverse so need to subtract debits and add
//                                        // credits
//                                        closingOverdraftBalance = closingOverdraftBalance
//                                                        .add(dailyCredit).subtract(dailyDebit);
//
//                                }
//                        } catch (Exception e) {
//                                log.error("Overdraft Accual | Error fetching transaction history for day: "
//                                                + startDate.toString(), e);
//                        }
//                return closingOverdraftBalance;
//        }
//
//        public EODLogDataDto initializeEODActivityLogging(EODRunTriggerDto eodRunTriggerDto,
//                        int totalCount, String activityName) {
//
//                EODLogDataDto eodLogDataDtoTemplate = new EODLogDataDto();
//
//                eodLogDataDtoTemplate.setEocRunId(eodRunTriggerDto.getEocRunId());
//                eodLogDataDtoTemplate.setEocRunName(eodRunTriggerDto.getEocRunName());
//                eodLogDataDtoTemplate.setStageId(eodRunTriggerDto.getStageId());
//                eodLogDataDtoTemplate.setStageName(eodRunTriggerDto.getStageName());
//                eodLogDataDtoTemplate.setModule(eodRunTriggerDto.getModule());
//                eodLogDataDtoTemplate.setImpactedDatabaseTables(
//                                List.of("lm_overdraft_contract", "lm_overdraft_session", "lm_overdraft_transaction"));
//                eodLogDataDtoTemplate.setBranchCode(eodRunTriggerDto.getBranchCode());
//                eodLogDataDtoTemplate.setBranchName(eodRunTriggerDto.getBranchName());
//                eodLogDataDtoTemplate.setTotalNumberOfStages(eodRunTriggerDto.getTotalNumberOfStages());
//                eodLogDataDtoTemplate.setTotalNumberOfActivities(eodRunTriggerDto.getTotalNumberOfActivities());
//                eodLogDataDtoTemplate.setLogLevel("Info");
//                eodLogDataDtoTemplate.setTotalCount(totalCount);
//                eodLogDataDtoTemplate.setSortCode(eodRunTriggerDto.getSortCode());
//                eodLogDataDtoTemplate.setRetry(eodRunTriggerDto.isRetry());
//                eodLogDataDtoTemplate.setCoreBankingDate(eodRunTriggerDto.getCoreBankingDate());
//
//                eodLogDataDtoTemplate.setCobDate(eodRunTriggerDto.getCobDate());
//
//                eodLogDataDtoTemplate.setActivityId(eodRunTriggerDto.getActivityId());
//                eodLogDataDtoTemplate.setActivityName(activityName);
//
//                // Log EOD session start
//                EODLogDataDto eodLogDataDto = new EODLogDataDto();
//
//                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);
//
//                eodLogDataDto.setActivityStatus("Initiated");
//                eodLogDataDto.setLogMessage(String.format("Initiated %s EOD Process", activityName));
//                eodLogDataDto.setTimeStamp(LocalDateTime.now());
//
//                // If total count is zero then flag will return false
//                logEODActivity(eodLogDataDto, totalCount == 0);
//
//                return eodLogDataDtoTemplate;
//
//        }
//
//        public void logEODActivity(EODLogDataDto eodLogDataDto, boolean hasActivityRunEnded) {
//
//                try {
//                        EODLogDto eodLogDto = new EODLogDto();
//
//                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
//
//                        eodLogDto.setLogData(List.of(eodLogDataDto));
//
//                        eodActivityLoggingClient.logEODActivity(eodLogDto);
//
//                        log.info("logging EOC accrual activity {}", eodLogDto.toString());
//
//                        // Run notification if Activity has ended
//                        if (hasActivityRunEnded) {
//                                EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder()
//                                                .ActivityRunId(eodLogDataDto.getEocRunId())
//                                                .Status(true)
//                                                .CurrentlyRunningEoCId(eodLogDataDto.getEocRunId())
//                                                .CycleId(eodLogDataDto.getEocRunId())
//                                                .BranchCode(eodLogDataDto.getBranchCode())
//                                                .BranchName(eodLogDataDto.getBranchName())
//                                                .build();
//                                eoDActivityEndNotificationClient.logEODEndActivityNotification(eodEndNotificationDto);
//                        }
//
//                } catch (Exception ex) {
//                        log.info("Error logging EOC accrual activity {}", ex.getMessage());
//                }
//
//        }
//
//        private AccrualTransactionProcessingResult postJournalInterestAccrual(OverdraftContractModel overdraft,
//                        BigDecimal amount, List<LocalDate> datesAccruedFor, LocalDate cobDate) throws Exception {
//
//                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//                JournalResponseStatus response = null;
//                TransactionJournalDto transactionJournalDto = null;
//
//                try {
//
//                        String recordBranchCode = commonUtil.getUserAndBranchCodeUsingOverDraftApprovedById(overdraft);
//                        // get loan product accounting entry details
//                        ProductResponseDto productResponseDto = productDetails
//                                        .retrieveProductDetails(overdraft.getProductId());
//                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                                        productResponseDto.getResponseData().getAccountingEntries(),
//                                        AccountEventEnum.InterestAccrual);
//
//                        final String[] recordBranchCodeHolder = { recordBranchCode };
//
//                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//
//                                log.info("Overdraft Interest Accrual for Overdraft contract {} | Ledger account number {}", overdraft.getId(), ledger.getAccountNumber());
//
//                                Optional<String> accountNumberOpt = (recordBranchCodeHolder[0] == null) ? Optional.of(ledger.getAccountNumber()) : commonUtil.getAccountNumberFromAccountTable(ledger.getAccountNumber(), recordBranchCodeHolder[0]);
//
//                                // Use the retrieved account number or fallback to ledger account number
//                                String ledgerAccountNumber = accountNumberOpt.orElse(ledger.getAccountNumber());
//
//                                if (ledger.getType().equalsIgnoreCase("Debit")) {
//                                        DebitEntries debitEntry = DebitEntries.builder()
//                                                        .debitAccountNumber(ledgerAccountNumber)
//                                                        .debitNarration(String.format(
//                                                                        "Overdraft Interest Accrual - Loan: %s - Loan Ref: %s - For dates %s",
//                                                                        overdraft.getProductName(),
//                                                                        overdraft.getAccountNumber(),
//                                                                        datesAccruedFor.stream().map(LocalDate::toString).collect(Collectors.joining(" ,"))))
//                                                        .debitAmount(roundBigDecimalAmount(amount))
//                                                        .build();
//
//                                        debitEntries.add(debitEntry);
//                                } else {
//                                        CreditEntries creditEntry = CreditEntries.builder()
//                                                        .creditAccountNumber(ledgerAccountNumber)
//                                                        .creditNarration(String.format(
//                                                                        "Overdraft Interest Accrual - Loan: %s - Loan Ref: %s - For dates %s",
//                                                                        overdraft.getProductName(),
//                                                                        overdraft.getAccountNumber(),
//                                                                        datesAccruedFor.stream().map(LocalDate::toString).collect(Collectors.joining(" ,"))))
//                                                        .creditAmount(roundBigDecimalAmount(amount))
//                                                        .build();
//
//                                        creditEntries.add(creditEntry);
//                                }
//
//                        });
//
//                        recordBranchCode = recordBranchCodeHolder[0] == null ? branchCode : recordBranchCodeHolder[0];
//
//                        transactionJournalDto = TransactionJournalDto.builder()
//                                        .requestId(UUID.randomUUID().toString())
//                                        .initiatedBy(SYSTEM_NAME)
//                                        .approvedBy(SYSTEM_NAME)
//                                        .transactionCategory(TRANSACTION_CATEGORY)
//                                        .loanContractId(overdraft.getAccountNumber())
//                                        .transactionSource(TRANSACTION_SOURCE)
//                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
//                                        .initiatedByBranchCode(recordBranchCode)
//                                        .approvedByBranchCode(recordBranchCode)
//                                        .thirdPartySource(SYSTEM_NAME)
//                                        .currencyCode(overdraft.getCurrency())
//                                        .approvedDate(getUTCDateTimeStampAt2AM())
//                                        .initiatedDate(getUTCDateTimeStampAt2AM())
//                                        .valueDate(String.valueOf(cobDate))
//                                        .isFuture(false)
//                                        .isCrossCurrency(false)
//                                        .channelId(CHANNEL_ID)
//                                        .creditEntries(creditEntries)
//                                        .debitEntries(debitEntries)
//                                        .build();
//
//                        response = loanDisbursementService
//                                        .postJournalEntry(transactionJournalDto);
//                        log.info("Overdraft Interest Accrual | Overdraft Interest journal posted | {}", response);
//
//                } catch (Exception e) {
//                        log.error("Overdraft Interest Accrual | Overdraft Interest journal  | " + amount + " ", e);
//                }
//                return new AccrualTransactionProcessingResult(transactionJournalDto, response, debitEntries,
//                        creditEntries);
//        }
//
//        private void postPenaltyAccrualJournal(OverdraftContractModel overdraft, BigDecimal penalty,
//                        List<LocalDate> daysToAccrueFor, LocalDate cobDate) {
//
//                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//                try {
//                        String recordBranchCode = commonUtil.getUserAndBranchCodeUsingOverDraftApprovedById(overdraft);
//
//                        ProductResponseDto productResponseDto = productDetails
//                                        .retrieveProductDetails(overdraft.getProductId());
//                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                                        productResponseDto.getResponseData().getAccountingEntries(),
//                                        AccountEventEnum.PenaltyAccrual);
//
//                        final String[] recordBranchCodeHolder = { recordBranchCode };
//
//                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//
//                                log.info("Overdraft Penalty Accrual for Overdraft contract {} | Ledger account number {}", overdraft.getId(), ledger.getAccountNumber());
//
//                                Optional<String> accountNumberOpt = (recordBranchCodeHolder[0] == null) ? Optional.of(ledger.getAccountNumber()) : commonUtil.getAccountNumberFromAccountTable(ledger.getAccountNumber(), recordBranchCodeHolder[0]);
//
//                                // Use the retrieved account number or fallback to ledger account number
//                                String ledgerAccountNumber = accountNumberOpt.orElse(ledger.getAccountNumber());
//
//                                if (ledger.getType().equalsIgnoreCase("DEBIT")) {
//                                        DebitEntries debitEntry = DebitEntries.builder()
//                                                        .debitAccountNumber(ledgerAccountNumber)
//                                                        .debitNarration("Penalty Accrual - Overdraft "
//                                                                        + overdraft.getProductName()
//                                                                        + " - Overdraft contract "
//                                                                        + overdraft.getId() + " date(s) accrued for - "
//                                                                        + daysToAccrueFor.stream().map(LocalDate::toString).collect(Collectors.joining(" ,")))
//                                                        .debitAmount(roundBigDecimalAmount(penalty))
//                                                        .build();
//
//                                        debitEntries.add(debitEntry);
//                                } else {
//                                        CreditEntries creditEntry = CreditEntries.builder()
//                                                        .creditAccountNumber(ledgerAccountNumber)
//                                                        .creditNarration("Penalty Accrual - Overdraft "
//                                                                        + overdraft.getProductName()
//                                                                        + " - Overdraft contract "
//                                                                        + overdraft.getId() + " date accrued for - "
//                                                                        + daysToAccrueFor.stream().map(LocalDate::toString).collect(Collectors.joining(" ,")))
//                                                        .creditAmount(roundBigDecimalAmount(penalty))
//                                                        .build();
//
//                                        creditEntries.add(creditEntry);
//                                }
//                        });
//
//                        recordBranchCode = recordBranchCodeHolder[0] == null ? branchCode : recordBranchCodeHolder[0];
//
//                        TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                                        .requestId(UUID.randomUUID().toString())
//                                        .initiatedBy(SYSTEM_NAME)
//                                        .approvedBy(SYSTEM_NAME)
//                                        .transactionCategory(TRANSACTION_CATEGORY)
//                                        .loanContractId(overdraft.getId().toString())
//                                        .transactionSource(TRANSACTION_SOURCE)
//                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
//                                        .initiatedByBranchCode(recordBranchCode)
//                                        .approvedByBranchCode(recordBranchCode)
//                                        .thirdPartySource(SYSTEM_NAME)
//                                        .currencyCode(overdraft.getCurrency())
//                                        .approvedDate(getUTCDateTimeStampAt2AM())
//                                        .initiatedDate(getUTCDateTimeStampAt2AM())
//                                        .valueDate(String.valueOf(cobDate))
//                                        .isFuture(false)
//                                        .isCrossCurrency(false)
//                                        .channelId(CHANNEL_ID)
//                                        .creditEntries(creditEntries)
//                                        .debitEntries(debitEntries)
//                                        .build();
//
//                        JournalResponseStatus response = loanDisbursementService
//                                        .postJournalEntry(transactionJournalDto);
//                        log.info("EodOverdraftService | Penalty accrual journal posted | For {} | {}", daysToAccrueFor.stream().map(LocalDate::toString).collect(Collectors.joining(" ,")),
//                                        response);
//
//                } catch (Exception e) {
//                        log.error("EodOverdraftService | Error processing penalty accrual | For {} | {}", penalty,
//                                daysToAccrueFor.stream().map(LocalDate::toString).collect(Collectors.joining(" ,")), e);
//                }
//        }
//
//        public List<ActiveTransaction> fetchAllTransactionsByDateRangeAndAccountNo(
//                String accountNo, String dateCreated, String dueDate, String transactionType) {
//
//                log.info("EodOverdraftService | Fetching transactions for Account: {}, Start Date: {}, End Date: {}, Transaction Type: {}",
//                        accountNo, dateCreated, dueDate, transactionType);
//
//                List<ActiveTransaction> accounts = new ArrayList<>();
//                LocalDate startDate = null;
//                LocalDate endDate = null;
//
//                try {
//                        // Convert string dates safely
//                        if (dateCreated != null && !dateCreated.isEmpty()) {
//                                startDate = LocalDate.parse(dateCreated);
//                        }
//                        if (dueDate != null && !dueDate.isEmpty()) {
//                                endDate = LocalDate.parse(dueDate);
//                        }
//
//                        log.info("Parsed Start Date: {}, Parsed End Date: {}", startDate, endDate);
//
//                        // Fetch transactions
//                        accounts = activeTransactionRepository.fetchAllTransactionsByDateRangeAndAccountNo(
//                                accountNo, startDate, endDate, transactionType);
//
//                        log.info("EodOverdraftService | Successfully retrieved {} transactions", accounts.size());
//
//                } catch (DateTimeParseException e) {
//                        log.error("EodOverdraftService | Invalid date format: Start Date = {}, End Date = {} | Error: {}",
//                                dateCreated, dueDate, e.getMessage(), e);
//                } catch (Exception e) {
//                        log.error("EodOverdraftService | Error fetching transactions for Account: {}, Start Date: {}, End Date: {}, Transaction Type: {} | Exception: {}",
//                                accountNo, dateCreated, dueDate, transactionType, e.getMessage(), e);
//                }
//
//                return accounts;
//        }
//
//}
