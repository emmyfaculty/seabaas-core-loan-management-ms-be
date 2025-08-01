package co.peerless.seabaas.services;

import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.dto.AccountingEntryDto;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.EODRunTriggerDto;
import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.request.TransactionJournalDto.CreditEntries;
import co.peerless.seabaas.dto.request.TransactionJournalDto.DebitEntries;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.enums.OverdraftContractStatus;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.LoanCobDate;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.model.lms.OverdraftContractModel;
import co.peerless.seabaas.repository.lms.EODAccrualRecordRepository;
import co.peerless.seabaas.repository.lms.LoanCobDateRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.repository.lms.OverdraftContractRepository;
import co.peerless.seabaas.services.kafka.EODKafkaProducer;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.Constants.EOD_CUSTOMER_LOAN_ACCRUALS;
import static co.peerless.seabaas.util.Constants.EOD_LOAN_REPAYMENTS;
import static co.peerless.seabaas.util.Constants.EOD_LOAN_REPAYMENTS_REMINDERS;
import static co.peerless.seabaas.util.Constants.EOD_OVERDRAFT_ACCRUALS;
import static co.peerless.seabaas.util.Constants.EOD_OVERDRAFT_CAPITALIZATION;
import static co.peerless.seabaas.util.Constants.LOAN_DISBURSEMENT;
import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

/**
 * Service class responsible for handling end-of-day (EOD) operations.
 * <p>
 * This service encapsulates the logic for executing all necessary operations that need to be performed
 * at the end of each business day. This could include updating account balances,
 * accruing interest, applying fees, and ensuring that all financial activities are properly recorded
 * for the day.
 * </p>
 **/
 @Service
@RequiredArgsConstructor
public class EODService {
        private final LoanRepository loanRepository;
        private final Logger log = LoggerFactory.getLogger(this.getClass());
//        @Autowired
//        private LoggerUtil log;
        private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
        private final LoanDisbursementService loanDisbursementService;
        private final RetrieveProductCreditFactoryDetails productDetails;
        private final SystemsAuditUtil systemsAuditUtil;
        private final AuditLogPublisherService auditLogPublisherService;
        private final ObjectMapper objectMapper;
        private final LoanRequestRepository loanRequestRepository;
        private final OverdraftContractRepository overdraftContractRepository;
        private final EODInterestAccrualService eodInterestAccrualService;
        private final EODLoanRepaymentService eodLoanRepaymentService;
        private final EODOverdraftService eodOverdraftService;
        private final EODKafkaProducer kafkaProducer;
        private final EODAccrualRecordRepository eodAccrualRecordRepository;
        private final CommonUtil commonUtil;

        private final LoanCobDateRepository loanCobDateRepository;

        private final LoanTranchRepository loanTranchRepository;

        private final String CHANNEL_ID = "EOC_001";
        private final String COB_DATE_ID ="49436cf3-7682-49df-a4ea-9d3f83cb9860";

        private JournalResponseStatus journalResponseStatus;
        Map<String, String> changedFields = new HashMap<>();
        private final PropConfigs propConfigs;
        private final CamsService camsService;

        @Autowired
        @Qualifier("alternateAsyncExecutor")
        private AsyncTaskExecutor alternateAsyncExecutor;


//        @Async
        public void runEODService(HttpServletRequest httpServletRequest,
                                  Map<String, String> loanMap, List<EODRunTriggerDto> eodRequestDto) {
                LocalDateTime startTime = LocalDateTime.now();
                log.info("EodActivitiesService | STARTED {}", eodRequestDto);

                try {

                        Map<UUID, ProductResponseDto> inMemoryProductCache = new HashMap<>();

//                        EODRunTriggerDto eodRunTriggerLoanAccrual = eodRequestDto.stream()
//                        .filter(eodTrigger ->
//                                eodTrigger.getActivityName().equalsIgnoreCase(EOD_CUSTOMER_LOAN_ACCRUALS))
//                        .findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerLoanRepayment = eodRequestDto.stream()
                                .filter(eodTrigger ->
                                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS))
                                .findFirst().orElse(null);

                        EODRunTriggerDto eodLoanDisbursement = eodRequestDto.stream()
                                .filter(eodTrigger ->
                                        eodTrigger.getActivityName().equalsIgnoreCase(LOAN_DISBURSEMENT))
                                .findFirst().orElse(null);




//                        EODRunTriggerDto eodRunTriggerOverdraftAccrual = eodRequestDto.stream()
//                                .filter(eodTrigger ->
//                                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_ACCRUALS))
//                                .findFirst().orElse(null);
//
//                        EODRunTriggerDto eodRunTriggerOverdraftCapitalization = eodRequestDto.stream()
//                                .filter(eodTrigger ->
//                                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_CAPITALIZATION))
//                                .findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerLoanRepaymentReminders = eodRequestDto.stream()
                                .filter(eodTrigger ->
                                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS_REMINDERS))
                                .findFirst().orElse(null);

                        //Return disbursed loans
//                        List<LoanModel> disbursedLoans = eodRunTriggerLoanAccrual != null ? loanRepository.findAllByStatus(LoanStatus.DISBURSED) : null;

//                        List<OverdraftContractStatus> statuses = Arrays.asList(OverdraftContractStatus.ACTIVE, OverdraftContractStatus.INACTIVE, OverdraftContractStatus.EXPIRED);
//
//                        List<OverdraftContractModel> overdraftContracts = (eodRunTriggerOverdraftCapitalization != null || eodRunTriggerOverdraftAccrual != null)
//                                        ? overdraftContractRepository.findAllByStatusIn(statuses)
//                                        : null;

                        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

                        if(eodLoanDisbursement != null) {
                                processScheduledDisbursement(loanMap, httpServletRequest, auditMetaInfoDto, eodLoanDisbursement.getCobDate());
                        }

//                        CompletableFuture<Void> loanInterestAccrual = null;
//                        CompletableFuture<Void> overdraftInterestAccrual = null;


//                        if (eodRunTriggerLoanAccrual != null) {
//                                loanInterestAccrual = CompletableFuture.runAsync(() -> {
//                                        eodInterestAccrualService.processInterestAccrualForDisbursedLoansPerProduct(disbursedLoans, eodRunTriggerLoanAccrual, inMemoryProductCache, false);
//                                }, alternateAsyncExecutor)
//                                .exceptionally(ex -> {return null; });
//                        }

//                        if (eodRunTriggerOverdraftAccrual != null) {
//                                overdraftInterestAccrual = CompletableFuture.runAsync(() -> {
//                                        eodOverdraftService.overdraftEODAccrualActivities(overdraftContracts, eodRunTriggerOverdraftAccrual, false);
//                                }, alternateAsyncExecutor)
//                                .exceptionally(ex -> {return null; });
//
//                        }
                        Optional<LoanCobDate> loanCobDate = loanCobDateRepository.findById(UUID.fromString(COB_DATE_ID));
                        if(loanCobDate.isPresent()){
                                if(eodRunTriggerLoanRepayment != null && eodRunTriggerLoanRepayment.getCobDate() != null && eodRunTriggerLoanRepayment.getCobDate().isAfter(loanCobDate.get().getCobDate())) {
                                        loanCobDateRepository.updateCobDateById(UUID.fromString(COB_DATE_ID), eodRunTriggerLoanRepayment.getCobDate());
//                                        if(loanInterestAccrual != null) {
//                                                loanInterestAccrual.join();
//                                        }
                                        final List<LoanRepaymentScheduleModel> loansDueForRepayment = eodRunTriggerLoanRepayment != null ?
                                                loanRepaymentScheduleRepository.findAllUnpaidSchedules() : null;
                                        eodLoanRepaymentService.processEODForDueRepayments(loansDueForRepayment, eodRunTriggerLoanRepayment, inMemoryProductCache, false);
                                }

                        }


//                        if (eodRunTriggerOverdraftCapitalization != null) {
//                                if(overdraftInterestAccrual != null) {
//                                        overdraftInterestAccrual.join();
//                                }
//                                eodOverdraftService.overdraftEODCapitalizationActivities(overdraftContracts, eodRunTriggerOverdraftCapitalization, false);
//                        }

                        // run loan performance classification for all loans after all processes
//                        CompletableFuture.runAsync(() -> {
//                                if(disbursedLoans != null){
//                                        disbursedLoans.forEach(loan -> commonUtil.loanPerformance(loan, eodRequestDto.get(0).getCobDate()));
//                                }
//                        });


                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                                        "",
                                        "", startTime, "run-eod-service", changedFields.toString(),
                                        auditMetaInfoDto.getDebitAccountLedgers(),
                                        auditMetaInfoDto.getCreditAccountLedgers(),
                                        auditMetaInfoDto.getLoanEntryInformation(),
                                        auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProductName(), null,
                                        null, httpServletRequest);

                } catch (Exception ex) {
                        log.error("Error executing EodService | runEODService | {}",
                                        CommonUtil.getStackTraceAsString(ex, 4));
                }

        }


        @Async
        public void runNewEODService(HttpServletRequest httpServletRequest,
                                  Map<String, String> loanMap, List<EODRunTriggerDto> eodRequestDto) {
                LocalDateTime startTime = LocalDateTime.now();
                log.info("EodActivitiesService | STARTED");
                try {
                        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

//                        processScheduledDisbursement(loanMap, httpServletRequest, auditMetaInfoDto, eodRequestDto.getFirst().getCobDate());

                        EODRunTriggerDto eodRunTriggerLoanRepayment = eodRequestDto.stream()
                                .filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS))
                                .findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerLoanAccrual = eodRequestDto.stream()
                                .filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_CUSTOMER_LOAN_ACCRUALS))
                                .findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerOverdraftAccrual = eodRequestDto.stream()
                                .filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_ACCRUALS))
                                .findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerOverdraftCapitalization = eodRequestDto.stream()
                                .filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_CAPITALIZATION))
                                .findFirst().orElse(null);

                        List<CompletableFuture<SendResult<String, Object>>> accrualFutures = new ArrayList<>();

                        List<CompletableFuture<SendResult<String, Object>>> overdraftAccrualFutures = new ArrayList<>();

                        List<LoanModel> disbursedLoans = null;

                        if (eodRunTriggerLoanAccrual != null) {
                                disbursedLoans = loanRepository.findAllByStatus(LoanStatus.DISBURSED);
                                int counter = 0;
                                for (LoanModel disbursedLoan : disbursedLoans) {
                                        counter++;
                                        boolean isLast = false;

                                        if(counter == disbursedLoans.size() - 1) {
                                                isLast = true;
                                        }
                                        CompletableFuture<SendResult<String, Object>>  future = kafkaProducer.sendEODMessage(propConfigs.getLoanAccrualTopic(),
                                                objectMapper.convertValue(disbursedLoan, LoanModel.class), isLast, eodRunTriggerLoanAccrual);

                                        accrualFutures.add(future);
                                }
                        }

                        if (eodRunTriggerOverdraftAccrual != null) {
                                int counter = 0;
                                List<OverdraftContractModel> activeOverdraftContracts = overdraftContractRepository.findAllByStatus(OverdraftContractStatus.ACTIVE);

                                for(OverdraftContractModel activeOverdraftContract : activeOverdraftContracts) {
                                        counter++;
                                        boolean isLast = false;

                                        if(counter == activeOverdraftContracts.size() - 1) {
                                                isLast = true;
                                        }

                                        CompletableFuture<SendResult<String, Object>> future = kafkaProducer.sendEODMessage(propConfigs.getOverdraftAccrualTopic(),
                                                activeOverdraftContract, isLast, eodRunTriggerOverdraftAccrual);

                                        overdraftAccrualFutures.add(future);
                                }

                        }

                        // Publish EOD events to Kafka topics
                        if (eodRunTriggerLoanRepayment != null) {
                                if(eodRunTriggerLoanAccrual != null) {
                                        CompletableFuture<Void> allOf = CompletableFuture
                                                .allOf(accrualFutures.toArray(new CompletableFuture[0]));

                                        allOf.join();
                                }
                                List<LoanRepaymentScheduleModel> loansDueForRepayments = loanRepaymentScheduleRepository.findAllUnpaidSchedules();

                                Map<UUID, List<LoanRepaymentScheduleModel>> dueLoanRepaymentsByLoanId = loansDueForRepayments
                                        .stream()
                                        .collect(Collectors.groupingBy(LoanRepaymentScheduleModel::getLoanId,
                                                Collectors.collectingAndThen(Collectors.toList(),
                                                        list -> list.stream()
                                                                .sorted(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate))
                                                                .collect(Collectors.toList()))));

                                int counter = 0;

                                for (Map.Entry<UUID, List<LoanRepaymentScheduleModel>> dueLoanRepaymentByLoanId : dueLoanRepaymentsByLoanId.entrySet()) {
                                        counter++;
                                        boolean isLast = false;

                                        if(counter == dueLoanRepaymentsByLoanId.size() - 1) {
                                                isLast = true;
                                        }
                                        kafkaProducer.sendEODMessage(propConfigs.getLoanRepaymentTopic(), dueLoanRepaymentByLoanId.getValue(), isLast, eodRunTriggerLoanRepayment);


                                }
                        }

                        if (eodRunTriggerOverdraftCapitalization != null) {
                                if(eodRunTriggerOverdraftAccrual != null) {
                                        CompletableFuture<Void> allOf = CompletableFuture
                                                .allOf(overdraftAccrualFutures.toArray(new CompletableFuture[0]));

                                        allOf.join();
                                }
                                List<OverdraftContractModel> activeOverdraftContracts = overdraftContractRepository.findAllByStatus(OverdraftContractStatus.ACTIVE);

                                int counter = 0;
                                for(OverdraftContractModel activeOverdraftContract: activeOverdraftContracts) {
                                        counter++;
                                        boolean isLast = false;

                                        if(counter == activeOverdraftContracts.size() - 1) {
                                                isLast = true;
                                        }

                                        kafkaProducer.sendEODMessage(propConfigs.getOverdraftCapitalizationTopic(), activeOverdraftContract, isLast, eodRunTriggerOverdraftCapitalization);
                                }
                        }

                        // run loan performance classification for all loans after all processes
                        if(disbursedLoans!=null){
                                disbursedLoans.forEach(loan -> commonUtil.loanPerformance(loan, eodRequestDto.get(0).getCoreBankingDate()));
                        }

                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                                "",
                                "", startTime, "run-eod-service", changedFields.toString(),
                                auditMetaInfoDto.getDebitAccountLedgers(),
                                auditMetaInfoDto.getCreditAccountLedgers(),
                                auditMetaInfoDto.getLoanEntryInformation(),
                                auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProductName(), null,
                                null, httpServletRequest);

                } catch (Exception ex) {
                        log.error("Error executing EodService | runEODService | {}", CommonUtil.getStackTraceAsString(ex, 4));
                }
        }

        private void processScheduledDisbursement(Map<String, String> loanMap,
                                                  HttpServletRequest httpServletRequest, AuditMetaInfoDto auditMetaInfoDto, LocalDate cobDate) {
                log.info("Processing Loan disbursement for processScheduledDisbursement " + cobDate);

                EocDateChangeResponse.Value businessData = camsService.eocDate();
                if (businessData == null || businessData.getDate() == null) {
                        throw new BadRequestException("Error Running loan schedule disbursement, Error retrieving business date");
                }
                LocalDate localDate = LocalDate.parse(businessData.getDate());

                String accessToken = CommonUtil.getCurrentUserToken();
                loanRequestRepository
                                .findAllByStatusInAndLoanTypeNameIn(Arrays.asList(LoanStatus.APPROVED),
                                                Arrays.asList(LoanTypesEnum.CORPORATE.name(),
                                                                LoanTypesEnum.INDIVIDUAL.name()))
                                .stream()
                                .filter((loanRequestModel) ->CommonUtil.hasAnyDueDisbursement(loanRequestModel, localDate))
                                .filter((loanRequestModel) ->loanRequestModel.getLoanAccount() != null)
                                .forEach(loanRequest -> {
                                        log.info("Processing Loan disbursement for Loan Request ID ["
                                                        + loanRequest.getRequestId() + "]");
                                        try {
                                                Collection<LoanTranchModel> loanDisbursements = loanTranchRepository
                                                                .findAllByRequestId(loanRequest.getRequestId());
                                                loanDisbursementService.disburseLoanToCustomer(loanRequest,
                                                                loanDisbursements, loanMap,
                                                                auditMetaInfoDto);
                                        } catch (Exception e) {
                                                log.error(
                                                                "EodActivitiesService | Error disbursing loan for Loan Request ID ["
                                                                                + loanRequest.getLoanId() + "]",
                                                                e);
                                                return;
                                        }
                                });
        }

        ///////////////////////////////////////////////////////////////////////////////////////////////////

        public void interestAccrualOnDisbursment(LoanModel loan, String accessToken) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                                .findByLoanId(loan.getLoanId());
                loanRepaymentSchedule.forEach(schedule -> {
                        schedule.setInterestAccrued(schedule.getInterest());
                        loanRepaymentScheduleRepository.save(schedule);

                        try {
                                ProductResponseDto productResponseDto = productDetails
                                                .retrieveProductDetails(loan.getProductId());
                                Optional<AccountingEntryDto> accountingEntry = CommonUtil
                                                .findAccountingEntryByEventName(
                                                                productResponseDto.getResponseData()
                                                                                .getAccountingEntries(),
                                                                AccountEventEnum.InterestAccrual);

                                accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                        if (ledger.getType().equalsIgnoreCase("Debit")) {
                                                DebitEntries debitEntry = DebitEntries.builder()
                                                                .debitAccountNumber(ledger.getAccountNumber())
                                                                .debitNarration("Interest Accrual - Loan "
                                                                                + loan.getProductName() + " - Loan Ref "
                                                                                + loan.getLoanAccount())
                                                                .debitAmount(schedule.getInterestAccrued())
                                                                .build();

                                                debitEntries.add(debitEntry);
                                        } else {
                                                CreditEntries creditEntry = CreditEntries.builder()
                                                                .creditAccountNumber(ledger.getAccountNumber())
                                                                .creditNarration("Interest Accrual - Loan "
                                                                                + loan.getProductName() + " - Loan Ref "
                                                                                + loan.getLoanAccount())
                                                                .creditAmount(roundBigDecimalAmount(
                                                                                schedule.getInterest()))
                                                                .build();

                                                creditEntries.add(creditEntry);
                                        }

                                });

                                TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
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
                                                .channelId(CHANNEL_ID)
                                                .creditEntries(creditEntries)
                                                .debitEntries(debitEntries)
                                                .build();

                                // Post Journal accrued to customer account
                                journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
                                log.info("EodActivitiesService | Interest accured on disbusment journal posted | ",
                                                journalResponseStatus.getJournal_response_body());
                        } catch (Exception e) {
                                log.error("Error processing payment", e);
                                return;
                        }
                });
        }
}
