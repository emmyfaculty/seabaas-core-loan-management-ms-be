package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.util.CommonUtil.*;
import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.request.EODAccuralLogObjectDto;
import com.bazaratech.seabaas.dto.request.EODLogDataDto;
import com.bazaratech.seabaas.dto.request.EODLogDto;
import com.bazaratech.seabaas.dto.request.EODOverdraftLogObjectDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.request.OverdraftTransactionDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.OverdraftSessionModel;
import com.bazaratech.seabaas.repository.OverdraftContractRepository;
import com.bazaratech.seabaas.repository.OverdraftSessionRepository;
import com.bazaratech.seabaas.repository.OverdraftTransactionRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.eod.EODActivityLoggingClient;

@Service
public class EODOverdraftService {

        private static final Logger log = LoggerFactory.getLogger(EODOverdraftService.class);

        private final RetrieveProductCreditFactoryDetails productDetails;
        private final OverdraftContractRepository overdraftContractRepository;
        private final OverdraftSessionRepository overdraftSessionRepository;
        private final OverdraftService overdraftService;
        private final LoanDisbursementService loanDisbursementService;
        private final EODActivityLoggingClient eodActivityLoggingClient;
        private final AccountRetrieverClient accountRetrieverClient;
        private final ObjectMapper objectMapper;

        private final String branchCode = "HQ";
        private final String SYSTEM_NAME = "loan management service";

        public EODOverdraftService(RetrieveProductCreditFactoryDetails productDetails,
                        OverdraftContractRepository overdraftContractRepository,
                        OverdraftSessionRepository overdraftSessionRepository, OverdraftService overdraftService,
                        LoanDisbursementService loanDisbursementService,
                        EODActivityLoggingClient eodActivityLoggingClient,
                        AccountRetrieverClient accountRetrieverClient, ObjectMapper objectMapper) {
                this.productDetails = productDetails;
                this.overdraftContractRepository = overdraftContractRepository;
                this.overdraftSessionRepository = overdraftSessionRepository;
                this.loanDisbursementService = loanDisbursementService;
                this.eodActivityLoggingClient = eodActivityLoggingClient;
                this.overdraftService = overdraftService;
                this.accountRetrieverClient = accountRetrieverClient;
                this.objectMapper = objectMapper;
        }

        public void overDraftEODActivites(List<OverdraftContractModel> activeOverdraftContracts,
                        EODRunTriggerDto eodRunTriggerDtoAccural, EODRunTriggerDto eodRunTriggerDtoCap) {

                // check for expired overdraft contracts and set to expired
                for (OverdraftContractModel overdraftContract : activeOverdraftContracts) { // change to tenor
                        if (overdraftContract.getExpiryDate() != null
                                        && overdraftContract.getExpiryDate().isBefore(LocalDateTime.now())) {
                                overdraftContract.setStatus(OverdraftContractStatus.EXPIRED);
                                overdraftContractRepository.save(overdraftContract);

                                log.info("Overdraft Session | Overdraft contract has expired");
                        } else if (overdraftContract.getTenorDate() != null
                                        && overdraftContract.getTenorDate().isBefore(LocalDateTime.now())) {

                                if (overdraftContract.getOverdraftRolloverSpecification()
                                                .equals(OverdraftRolloverSpecificationEnum.AUTOMATIC)) {
                                        log.info("Overdraft Session | Overdraft contract has auto roll over enabled");

                                        OverdraftContractDto overdraftContractDto = new OverdraftContractDto();

                                        overdraftContractDto.setAccountNumber(overdraftContract.getAccountNumber());
                                        overdraftContractDto.setProductId(overdraftContract.getProductId());
                                        overdraftContractDto.setCustomerId(overdraftContract.getCustomerId());
                                        overdraftContractDto.setInterestRate(overdraftContract.getInterestRate());
                                        overdraftContractDto.setPenalRate(overdraftContract.getPenalRate());
                                        overdraftContractDto
                                                        .setOverdraftLimit(overdraftContract.getMaxPrincipalLimit());

                                        // setting tenor in days to reduce complexity
                                        int daysBetween = (int) ChronoUnit.DAYS.between(
                                                        overdraftContract.getExpiryDate(),
                                                        overdraftContract.getDateCreated().toLocalDateTime());

                                        overdraftContractDto.setTenor(daysBetween);
                                        overdraftContractDto.setTenorPeriod(LoanTenorPeriod.DAYS);
                                        overdraftContractDto
                                                        .setRolloverSpecification(overdraftContract
                                                                        .getOverdraftRolloverSpecification());
                                        overdraftContractDto.setInitiatedById(overdraftContract.getInitiatedById());
                                        overdraftContractDto.setInitiatedByName(overdraftContract.getInitiatedByName());
                                        overdraftContractDto.setApprovedById(overdraftContract.getApprovedById());
                                        overdraftContractDto.setApprovedByName(overdraftContract.getApprovedByName());
                                        overdraftContractDto.setExpiryDate(overdraftContract.getExpiryDate());

                                        overdraftService.createOverdraftContract(overdraftContractDto);

                                }
                        }

                }

                EODLogDataDto eodLogDataDtoTemplateCap = initializeEODActivityLogging(eodRunTriggerDtoCap,
                                activeOverdraftContracts.size(), EOD_OVERDRAFT_CAPITALIZATION);

                EODLogDataDto eodLogDataDtoCapitalization = new EODLogDataDto();
                BeanUtils.copyProperties(eodLogDataDtoTemplateCap, eodLogDataDtoCapitalization);
                final int[] countCap = { 0 };

                for (OverdraftContractModel overdraftContract : activeOverdraftContracts) {
                        boolean executorIsLast = activeOverdraftContracts.size() == countCap[0];

                        EODOverdraftLogObjectDto eodLogObjectDtoCap = new EODOverdraftLogObjectDto();

                        try {
                                if(overdraftContract.getLastCapitalizationDate() != null && LocalDateTime.now().getMonth() == overdraftContract.getLastCapitalizationDate().getMonth()){
                                 //skpping 
                                 eodLogDataDtoCapitalization.setLogMessage(String.format(
                                        "EodActivitiesService | Overdraft Capitalization | Skipping for id:%s",
                                        overdraftContract.getId()));
                                } else {
                                        overdraftCapitalisation(overdraftContract);
                                        eodLogDataDtoCapitalization.setLogMessage(String.format(
                                                "EodActivitiesService | Overdraft Capitalization | Successful Contract id:%s",
                                                overdraftContract.getId()));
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
                        eodLogDataDtoCapitalization.setActivityName(EOD_OVERDRAFT_ACCURALS);
                        eodLogDataDtoCapitalization.setTimeStamp(LocalDateTime.now());
                        eodLogDataDtoCapitalization.setLogObjects(List.of(eodLogObjectDtoCap));

                        logEODActivity(eodLogDataDtoCapitalization);

                }

                List<OverdraftSessionModel> activeOverdraftSessions = overdraftSessionRepository
                                .findAllByStatus("ACTIVE");
                EODLogDataDto eodLogDataDtoTemplateAccural = initializeEODActivityLogging(eodRunTriggerDtoAccural,
                                activeOverdraftSessions.size(), EOD_OVERDRAFT_ACCURALS);

                EODLogDataDto eodLogDataDtoAccural = new EODLogDataDto();
                BeanUtils.copyProperties(eodLogDataDtoTemplateAccural, eodLogDataDtoAccural);
                final int[] count = { 0 };

                for (OverdraftSessionModel overdraftSession : activeOverdraftSessions) {

                        boolean executorIsLast = activeOverdraftSessions.size() == count[0];

                        EODOverdraftLogObjectDto eodLogObjectDto = new EODOverdraftLogObjectDto();

                        try {
                                overdraftInterestAccural(overdraftSession);

                                eodLogObjectDto = EODOverdraftLogObjectDto.builder()
                                                .accountNumber(null)
                                                .contractId(overdraftSession.getOverdraftId())
                                                .reasonForFailure(null)
                                                .build();
                                eodLogDataDtoAccural.setLogObjects(List.of(eodLogObjectDto));
                                eodLogDataDtoAccural.setLogMessage(String.format(
                                                "EodActivitiesService | Overdraft accural | Successful Contract id:%s",
                                                overdraftSession.getOverdraftId()));
                                eodLogDataDtoAccural.setTotalSuccessful(1);
                                eodLogDataDtoAccural.setActivityStatus(EODStatusEnum.Failed.name());
                        } catch (Exception e) {

                                eodLogObjectDto = EODOverdraftLogObjectDto.builder()
                                                .accountNumber(null)
                                                .contractId(overdraftSession.getOverdraftId())
                                                .reasonForFailure(e.getMessage())
                                                .build();
                                eodLogDataDtoAccural.setLogObjects(List.of(eodLogObjectDto));
                                eodLogDataDtoAccural.setLogMessage(String.format(
                                                "EodActivitiesService | Overdraft accural | Failed Contract id:%s",
                                                e.getLocalizedMessage()));
                                eodLogDataDtoAccural.setTotalFailed(1);
                                eodLogDataDtoAccural.setActivityStatus(EODStatusEnum.Successful.name());

                        } finally {
                                count[0] += 1;
                        }

                        eodLogDataDtoAccural.setHasActivityRunEnded(executorIsLast);
                        eodLogDataDtoAccural.setActivityName(EOD_OVERDRAFT_ACCURALS);
                        eodLogDataDtoAccural.setTimeStamp(LocalDateTime.now());
                        eodLogDataDtoAccural.setLogObjects(List.of(eodLogObjectDto));

                        logEODActivity(eodLogDataDtoAccural);

                }

        }

        /////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

        public void overdraftCapitalisation(OverdraftContractModel overdraftContractModel)
                        throws JsonProcessingException {
                String token = CommonUtil.getCurrentUserToken();

                ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient
                                .fetchAccountDetails(overdraftContractModel.getAccountNumber(),
                                                CommonUtil.prependBearerToAccessToken(token));

                log.info("Overdraft Create | Account Details: {}",
                                objectMapper.writeValueAsString(accountdetails));

                if (accountdetails.getBody().getValue() == null) {
                        throw new NotFoundException("Account not found");
                }

                // get active overdraft session
                Optional<OverdraftSessionModel> activeOverdfraftSession = overdraftSessionRepository
                                .findByOverdraftIdAndStatus(overdraftContractModel.getId(),
                                                OverdraftContractStatus.ACTIVE.name());

                if (activeOverdfraftSession.isPresent()) {
                        OverdraftSessionModel thisActiveSession = activeOverdfraftSession.get();
                        BigDecimal totalOutstanding = thisActiveSession.getAccruedInterest()
                                        .add(thisActiveSession.getPenalty()).add(thisActiveSession.getTaxesAndCharges())
                                        .add(thisActiveSession.getPrincipal());

                        OverdraftTransactionDto newOverdraftTransaction = new OverdraftTransactionDto();
                        newOverdraftTransaction.setAccountNumber(overdraftContractModel.getAccountNumber());
                        newOverdraftTransaction.setAmount(totalOutstanding);
                        newOverdraftTransaction.setCustomerId(overdraftContractModel.getCustomerId());
                        newOverdraftTransaction.setNarration("End of Month Capitalization");
                        newOverdraftTransaction.setTransactionType(OverdraftTransactionTypeEnum.Withdrawal);
                        newOverdraftTransaction.setTransactionId(java.util.UUID.randomUUID());

                        overdraftService.registerOverdraftTransaction(newOverdraftTransaction, token);

                        overdraftContractModel.setLastCapitalizationDate(LocalDateTime.now());
                        overdraftContractRepository.save(overdraftContractModel);

                } else {
                        throw new NotFoundException("No active overdraft session found for this contract");
                }

        }

        public void overdraftInterestAccural(OverdraftSessionModel overdraftSession) {

                Optional<OverdraftContractModel> overdraftContractPromise = overdraftContractRepository
                                .findById(overdraftSession.getOverdraftId());

                if (overdraftContractPromise.isPresent()) {
                        OverdraftContractModel overdraftContract = overdraftContractPromise.get();

                        // check if overdraft contract is inactive and has no outstanding balance then
                        // make overdraft session inactive
                        if ((overdraftContract.getStatus() != OverdraftContractStatus.ACTIVE)
                                        && overdraftContract.getTotalPrincipal().equals(BigDecimal.ZERO)) {
                                overdraftSession.setStatus("INACTIVE");
                                overdraftSessionRepository.save(overdraftSession);

                                log.info("Overdraft Session | Overdraft contract is inactive and has no outstanding balance");
                                throw new InternalErrorException(
                                                "Overdraft Session | Overdraft contract is inactive and has no outstanding balance");
                        }

                        try {
                                // Calculate penal interest if loan is overdue
                                if (overdraftSession.getDueDate().isBefore(LocalDateTime.now())) {
                                        BigDecimal dpd = BigDecimal
                                                        .valueOf(ChronoUnit.DAYS.between(
                                                                        overdraftSession.getDueDate(),
                                                                        LocalDateTime.now()));

                                        BigDecimal penalInterest = ((overdraftContract.getPenalRate()
                                                        .divide(BigDecimal.valueOf(100), DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_UP))
                                                        .divide(BigDecimal.valueOf(365), DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_UP))
                                                        .multiply(overdraftSession.getPrincipal())
                                                        .multiply(dpd);
                                        overdraftSession.setPenalty(
                                                        overdraftSession.getPenalty().add(penalInterest));
                                }
                        } catch (Exception e) {
                                log.error("Overdraft Session | Error calculating overdraft penal interest: ",
                                                e);
                                throw new InternalErrorException(" Error posting journal for overdraft contract : "
                                                + e.getLocalizedMessage());
                        }

                        try {

                                BigDecimal interestPeriod = BigDecimal.valueOf(ChronoUnit.DAYS
                                                .between(overdraftSession.getDateCreated().toLocalDateTime(),
                                                                LocalDateTime.now()));

                                BigDecimal overDraftInterest = ((overdraftContract.getInterestRate()
                                                .divide(BigDecimal.valueOf(100), DECIMAL_RESOLUTION,
                                                                RoundingMode.HALF_UP))
                                                .divide(BigDecimal.valueOf(365), DECIMAL_RESOLUTION,
                                                                RoundingMode.HALF_UP))
                                                .multiply(overdraftSession.getPrincipal())
                                                .multiply(interestPeriod);

                                overdraftSession.setAccruedInterest(
                                                overdraftSession.getAccruedInterest().add(overDraftInterest));
                                overdraftSession.setDateUpdated(new Timestamp(System.currentTimeMillis()));
                                overdraftSession.setLastEodDate(LocalDateTime.now());

                                if (overDraftInterest.compareTo(BigDecimal.ZERO) > 0) {
                                        postJournalInterestAccural(overdraftContract, overDraftInterest);
                                }

                        } catch (Exception e) {
                                log.error("Overdraft Session | Exception: ", e);
                                throw new InternalErrorException(" Error posting journal for overdraft contract : "
                                                + e.getLocalizedMessage());
                        }

                        overdraftSessionRepository.save(overdraftSession);

                } else {
                        log.error("Overdraft contract not found: ", overdraftSession.getOverdraftId());
                        throw new InternalErrorException("Overdraft contract not found");
                }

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

                eodLogDataDtoTemplate.setActivityId(UUID.randomUUID().toString());
                eodLogDataDtoTemplate.setActivityName(activityName);

                // Log EOD session start
                EODLogDataDto eodLogDataDto = new EODLogDataDto();

                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                eodLogDataDto.setActivityStatus("Initiated");
                eodLogDataDto.setLogMessage(String.format("Initiated %s EOD Process", activityName));
                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                logEODActivity(eodLogDataDto);

                return eodLogDataDtoTemplate;

        }

        public void logEODActivity(EODLogDataDto eodLogDataDto) {

                try {
                        EODLogDto eodLogDto = new EODLogDto();

                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        eodLogDto.setLogData(List.of(eodLogDataDto));

                        eodActivityLoggingClient.logEODActivity(eodLogDto);

                        log.info("logging EOC accural activity {}", eodLogDto.toString());

                } catch (Exception ex) {
                        log.info("Error logging EOC accural activity {}", ex.getMessage());
                }

        }

        private void postJournalMapping(OverdraftContractModel overdraft) throws Exception {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(overdraft.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.OverdraftMapping);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Debit")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration(String.format(
                                                                        "Overdraft Mapping - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .debitAmount(overdraft.getMaxPrincipalLimit())
                                                        .build();
                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration(String.format(
                                                                        "Overdraft Mapping - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .creditAmount(roundBigDecimalAmount(
                                                                        overdraft.getMaxPrincipalLimit()))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .loanContractId(overdraft.getAccountNumber())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(branchCode)
                                        .approvedByBranchCode(branchCode)
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(overdraft.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .isFuture(false)
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("Overdraft Creation | Overdraft mapping journal posted | ", response);

                } catch (Exception e) {
                        log.error("Overdraft Creation | Overdraft mapping journal  | "
                                        + overdraft.getMaxPrincipalLimit() + " ", e);
                        throw e;
                }
        }

        private void postJournalWithdrawal(OverdraftContractModel overdraft, BigDecimal amount) throws Exception {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(overdraft.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.OverdraftUsage);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {

                                if (ledger.getType().equalsIgnoreCase("Debit")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration(String.format(
                                                                        "Overdraft Withdrawal - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .debitAmount(roundBigDecimalAmount(amount))
                                                        .build();

                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration(String.format(
                                                                        "Overdraft Withdrawal - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .creditAmount(amount)
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .loanContractId(overdraft.getAccountNumber())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(branchCode)
                                        .approvedByBranchCode(branchCode)
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(overdraft.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .isFuture(false)
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("Overdraft Creation | Overdraft withdrawal journal posted | ", response);
                } catch (Exception e) {
                        log.error("Overdraft Creation | Overdraft withdrawal journal  | " + amount + " ", e);
                        throw e;
                }
        }

        private void postJournalPrincipalRepayment(OverdraftContractModel overdraft, BigDecimal amount)
                        throws Exception {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(overdraft.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.PrincipalRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {

                                if (ledger.getType().equalsIgnoreCase("Debit")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration(String.format(
                                                                        "Overdraft Principal Repayment - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .debitAmount(roundBigDecimalAmount(amount))
                                                        .build();

                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration(String.format(
                                                                        "Overdraft Principal Repayment - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .creditAmount(roundBigDecimalAmount(amount))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .loanContractId(overdraft.getAccountNumber())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(branchCode)
                                        .approvedByBranchCode(branchCode)
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(overdraft.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .isFuture(false)
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("Overdraft Principal Repayment | Overdraft withdrawal journal posted | ", response);

                } catch (Exception e) {
                        log.error("Overdraft Principal Repayment | Overdraft withdrawal journal  | " + amount + " ", e);
                        throw e;
                }
        }

        private void postJournalInterestRepayment(OverdraftContractModel overdraft, BigDecimal amount)
                        throws Exception {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(overdraft.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.InterestRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Debit")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration(String.format(
                                                                        "Overdraft Interest Repayment - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .debitAmount(roundBigDecimalAmount(amount))
                                                        .build();

                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration(String.format(
                                                                        "Overdraft Interest Repayment - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .creditAmount(roundBigDecimalAmount(amount))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .loanContractId(overdraft.getAccountNumber())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(branchCode)
                                        .approvedByBranchCode(branchCode)
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(overdraft.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .isFuture(false)
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("Overdraft Creation | Overdraft Interest Repayment journal posted | ", response);

                } catch (Exception e) {
                        log.error("Overdraft Creation | Overdraft Interest Repayment journal  | " + amount + " ", e);
                        throw e;
                }
        }

        private void postJournalPenaltyRepayment(OverdraftContractModel overdraft, BigDecimal amount) throws Exception {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(overdraft.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.PenaltyRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Debit")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration(String.format(
                                                                        "Overdraft Charges - Product: %s - Account number: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .debitAmount(roundBigDecimalAmount(amount))
                                                        .build();

                                        debitEntries.add(debitEntry);

                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration(String.format(
                                                                        "Overdraft Charges - Product: %s - Account number: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
                                                        .creditAmount(roundBigDecimalAmount(amount))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .loanContractId(overdraft.getAccountNumber())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(branchCode)
                                        .approvedByBranchCode(branchCode)
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(overdraft.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .isFuture(false)
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("Overdraft Creation | Overdraft Penalty Repayment journal posted | ", response);

                } catch (Exception e) {
                        log.error("Overdraft Creation | Overdraft Penalty Repayment journal  | " + amount + " ", e);
                        throw e;
                }
        }

        private void postJournalInterestAccural(OverdraftContractModel overdraft, BigDecimal amount) throws Exception {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(overdraft.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.InterestAccrual);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Debit")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration(String.format(
                                                                        "Overdraft Interest Accrual - Loan: %s - Loan Ref: %s",
                                                                        overdraft.getProductName(),
                                                                        overdraft.getAccountNumber()))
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

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .loanContractId(overdraft.getAccountNumber())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(branchCode)
                                        .approvedByBranchCode(branchCode)
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(overdraft.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .isFuture(false)
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("Overdraft Interest Accural | Overdraft Interest journal posted | ", response);

                } catch (Exception e) {
                        log.error("Overdraft Interest Accural | Overdraft Interest journal  | " + amount + " ", e);
                        throw e;
                }
        }

}