package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.configs.PropConfigs;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.AuditMetaInfoDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.model.lms.*;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.lms.LoanTranchModel;
import com.bazaratech.seabaas.model.lms.OverdraftContractModel;
import com.bazaratech.seabaas.repository.lms.*;
import com.bazaratech.seabaas.repository.lms.EODAccrualRecordRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.repository.lms.LoanRequestRepository;
import com.bazaratech.seabaas.repository.lms.LoanTranchRepository;
import com.bazaratech.seabaas.repository.lms.OverdraftContractRepository;
import com.bazaratech.seabaas.services.kafka.EODKafkaProducer;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.apache.camel.CamelContext;
import org.apache.camel.Exchange;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.builder.ExchangeBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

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
        //        private final Logger log = LoggerFactory.getLogger(this.getClass());
        @Autowired
        private LoggerUtil log;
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
        private final ProducerTemplate producerTemplate;
        private final CamelContext camelContext;
        private final EodInterestAndPenalAccrualService eodInterestAndPenalAccrualService;

        private final LoanCobDateRepository loanCobDateRepository;

        private final LoanTranchRepository loanTranchRepository;

        private final String CHANNEL_ID = "EOC_001";
        private final String COB_DATE_ID = "49436cf3-7682-49df-a4ea-9d3f83cb9860";

        private JournalResponseStatus journalResponseStatus;
        Map<String, String> changedFields = new HashMap<>();
        private final PropConfigs propConfigs;

        @Autowired
        @Qualifier("alternateAsyncExecutor")
        private AsyncTaskExecutor alternateAsyncExecutor;


        @Async
        public void runEODService(HttpServletRequest httpServletRequest, Map<String, String> loanMap, List<EODRunTriggerDto> eodRequestDto) {
                LocalDateTime startTime = LocalDateTime.now();
                log.info("EodActivitiesService | STARTED");

                try {

                        Map<UUID, ProductResponseDto> inMemoryProductCache = new HashMap<>();

                        EODRunTriggerDto eodRunTriggerLoanAccrual = eodRequestDto.stream().filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_CUSTOMER_LOAN_ACCRUALS)).findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerLoanRepayment = eodRequestDto.stream().filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS)).findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerOverdraftAccrual = eodRequestDto.stream().filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_ACCRUALS)).findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerOverdraftCapitalization = eodRequestDto.stream().filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_CAPITALIZATION)).findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerLoanRepaymentReminders = eodRequestDto.stream().filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS_REMINDERS)).findFirst().orElse(null);



                        if(eodRunTriggerLoanAccrual != null) {
                                eodInterestAndPenalAccrualService.processEODAccrualInterest(eodRequestDto);
//                                startInterestAccrualProcessing(eodRunTriggerLoanAccrual, inMemoryProductCache, eodRequestDto);
                        }

                        //Return disbursed loans
//                        List<LoanModel> disbursedLoans = eodRunTriggerLoanAccrual != null ? loanRepository.findAllByStatus(LoanStatus.DISBURSED) : null;

                        List<OverdraftContractModel> activeOverdraftContracts = eodRunTriggerOverdraftCapitalization != null || eodRunTriggerOverdraftAccrual != null ? overdraftContractRepository.findAllByStatus(OverdraftContractStatus.ACTIVE) : null;

                        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

//                        processScheduledDisbursement(loanMap, httpServletRequest, auditMetaInfoDto);

                        CompletableFuture<Void> loanInterestAccrual = null;
                        CompletableFuture<Void> overdraftInterestAccrual = null;




//                        if (eodRunTriggerLoanAccrual != null) {
//                                loanInterestAccrual = CompletableFuture.runAsync(() -> {
//                                        eodInterestAccrualService.processInterestAccrualForDisbursedLoansPerProduct(disbursedLoans, eodRunTriggerLoanAccrual, inMemoryProductCache, false);
//                                }, alternateAsyncExecutor).exceptionally(ex -> {
//                                        return null;
//                                });
//                        }

                        if (eodRunTriggerOverdraftAccrual != null) {
                                overdraftInterestAccrual = CompletableFuture.runAsync(() -> {
                                        eodOverdraftService.overdraftEODAccrualActivities(activeOverdraftContracts, eodRunTriggerOverdraftAccrual, false);
                                }, alternateAsyncExecutor).exceptionally(ex -> {
                                        return null;
                                });

                        }
                        Optional<LoanCobDate> loanCobDate = loanCobDateRepository.findById(UUID.fromString(COB_DATE_ID));
                        if (loanCobDate.isPresent()) {
                                if (eodRunTriggerLoanRepayment != null && eodRunTriggerLoanRepayment.getCobDate() != null && eodRunTriggerLoanRepayment.getCobDate().isAfter(loanCobDate.get().getCobDate())) {
                                        loanCobDateRepository.updateCobDateById(UUID.fromString(COB_DATE_ID), eodRunTriggerLoanRepayment.getCobDate());
                                        if (loanInterestAccrual != null) {
                                                loanInterestAccrual.join();
                                        }
                                        final List<LoanRepaymentScheduleModel> loansDueForRepayment = eodRunTriggerLoanRepayment != null ? loanRepaymentScheduleRepository.findAllUnpaidSchedules() : null;
                                        eodLoanRepaymentService.processEODForDueRepayments(loansDueForRepayment, eodRunTriggerLoanRepayment, inMemoryProductCache, false);
                                }

                        }


                        if (eodRunTriggerOverdraftCapitalization != null) {
                                if (overdraftInterestAccrual != null) {
                                        overdraftInterestAccrual.join();
                                }
                                eodOverdraftService.overdraftEODCapitalizationActivities(activeOverdraftContracts, eodRunTriggerOverdraftCapitalization, false);
                        }

//                         run loan performance classification for all loans after all processes
//                        CompletableFuture.runAsync(() -> {
//                                if (disbursedLoans != null) {
//                                        disbursedLoans.forEach(loan -> commonUtil.loanPerformance(loan, eodRequestDto.get(0).getCobDate()));
//                                }
//                        });


                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "run-eod-service", changedFields.toString(), auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), auditMetaInfoDto.getLoanEntryInformation(), auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProductName(), null, null, httpServletRequest);

                } catch (Exception ex) {
                        log.error("Error executing EodService | runEODService | {}", CommonUtil.getStackTraceAsString(ex, 4));
                }

        }

//        JobParameters jobParameters = new JobParametersBuilder()
//                .addLong("time", System.currentTimeMillis()) // Ensure uniqueness of parameters
//                .toJobParameters();
//
//                        jobLauncher.run(processLoanAccrualJob, jobParameters);
//
//        @Async
//        private void processData( EODRunTriggerDto eodRunTriggerLoanAccrual, Map<UUID,
//                ProductResponseDto> inMemoryProductCache, List<EODRunTriggerDto> eodRequestDto) {
//                try {
//                        List<LoanModel> disbursedLoans = loanRepository.findAllByStatusPaginated(LoanStatus.DISBURSED);
//                        CompletableFuture<Void> loanInterestAccrual = CompletableFuture.runAsync(() -> {
//                                eodInterestAccrualService.processInterestAccrualForDisbursedLoansPerProduct(disbursedLoans, eodRunTriggerLoanAccrual, inMemoryProductCache, false);
//                        }, alternateAsyncExecutor).exceptionally(ex -> {
//                                return null;
//                        });
//                        CompletableFuture.runAsync(() -> {
//                                if (disbursedLoans != null) {
//                                        disbursedLoans.forEach(loan -> commonUtil.loanPerformance(loan, eodRequestDto.get(0).getCobDate()));
//                                }
//                        });
//
//                }catch (Exception e) {
//                        e.printStackTrace();
//                }
//        }


//        public void startLoanProcessing(EODRunTriggerDto eodRunTriggerLoanAccrual,
//                                        Map<UUID, ProductResponseDto> inMemoryProductCache,
//                                        List<EODRunTriggerDto> eodRequestDto) {
//                try {
//                        // Set up properties for Camel route
//                        Map<String, Object> headers = new HashMap<>();
//                        headers.put("eodRunTriggerLoanAccrual", eodRunTriggerLoanAccrual);
//                        headers.put("inMemoryProductCache", inMemoryProductCache);
//                        headers.put("eodRequestDto", eodRequestDto);
//                        headers.put("page", 0);
//
//
//                        log.info("----------------");
//                        log.info(objectMapper.writeValueAsString(headers));
//                        log.info("----------------");
//
//                        producerTemplate.sendBodyAndHeaders("direct:startLoanProcessing", null, headers);
//
//                        log.info("Loan processing route triggered successfully.");
//                } catch (Exception e) {
//                        log.error("Error triggering loan processing route", e);
//                }
//        }

        public void startInterestAccrualProcessing(EODRunTriggerDto eodRunTriggerLoanAccrual,
                                                  Map<UUID, ProductResponseDto> inMemoryProductCache,
                                                  List<EODRunTriggerDto> eodRequestDto) {
                try {
                        // Build the Exchange
                        Exchange exchangeRequest = ExchangeBuilder.anExchange(camelContext)
                                .withBody(null)
                                .withHeader("eodRunTriggerLoanAccrual", eodRunTriggerLoanAccrual)
                                .withHeader("inMemoryProductCache", inMemoryProductCache)
                                .withHeader("eodRequestDto", eodRequestDto)
                                .withHeader("page", (eodRequestDto.get(0).getPage() != null && !eodRequestDto.get(0).getPage().isEmpty()) ? Integer.parseInt(eodRequestDto.get(0).getPage()) : 0)
                                .withHeader("isLastPage", false)
                                .build();

                        // Send the exchange to the Camel route
                        producerTemplate.send("direct:startLoanProcessing", exchangeRequest);

                        log.info("Loan processing route triggered successfully.");
                } catch (Exception e) {
                        log.error("Error triggering loan processing route", e);
                }
        }

        @Async
        private void processData(EODRunTriggerDto eodRunTriggerLoanAccrual,
                                 Map<UUID, ProductResponseDto> inMemoryProductCache,
                                 List<EODRunTriggerDto> eodRequestDto) {
                try {
                        // Define batch size
                        int batchSize = 10000;
                        int page = 0;
                        Page<LoanModel> loanPage;

                        do {
                                loanPage = loanRepository.findAllByStatusPaginated(LoanStatus.DISBURSED, PageRequest.of(page, batchSize));
                                List<LoanModel> disbursedLoans = loanPage.getContent();

                                // Log batch details
                                log.info("Processing batch {}: {} loans", page + 1, disbursedLoans.size());

                                if (!disbursedLoans.isEmpty()) {
                                        int finalPage = page;
                                        int finalPage1 = page;
                                        CompletableFuture<Void> loanInterestAccrual = CompletableFuture.runAsync(() -> {
                                                log.info("Starting interest accrual processing for batch {}", finalPage + 1);
                                                eodInterestAccrualService.processInterestAccrualForDisbursedLoansPerProduct(
                                                        disbursedLoans,
                                                        eodRunTriggerLoanAccrual,
                                                        inMemoryProductCache,
                                                        false
                                                );
                                                log.info("Completed interest accrual processing for batch {}", finalPage + 1);
                                        }, alternateAsyncExecutor).exceptionally(ex -> {
                                                log.error("Error during interest accrual processing for batch {}", finalPage1 + 1, ex);
                                                return null;
                                        });

                                        int finalPage2 = page;
                                        int finalPage3 = page;
                                        CompletableFuture.runAsync(() -> {
                                                log.info("Starting loan performance processing for batch {}", finalPage2 + 1);
                                                disbursedLoans.parallelStream().forEach(loan -> {
                                                        commonUtil.loanPerformance(loan, eodRequestDto.get(0).getCobDate());
                                                });
                                                log.info("Completed loan performance processing for batch {}", finalPage2 + 1);
                                        }, alternateAsyncExecutor).exceptionally(ex -> {
                                                log.error("Error during loan performance processing for batch {}", finalPage3 + 1, ex);
                                                return null;
                                        });

                                        CompletableFuture.allOf(loanInterestAccrual).join();
                                }

                                page++;
                        } while (!loanPage.isLast());

                        log.info("All batches processed successfully.");

                } catch (Exception e) {
                        log.error("Error processing data", e);
                }
        }




        @Async
        public void runNewEODService(HttpServletRequest httpServletRequest, Map<String, String> loanMap, List<EODRunTriggerDto> eodRequestDto) {
                LocalDateTime startTime = LocalDateTime.now();
                log.info("EodActivitiesService | STARTED");
                try {
                        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

                        processScheduledDisbursement(loanMap, httpServletRequest, auditMetaInfoDto);

                        EODRunTriggerDto eodRunTriggerLoanRepayment = eodRequestDto.stream().filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS)).findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerLoanAccrual = eodRequestDto.stream().filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_CUSTOMER_LOAN_ACCRUALS)).findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerOverdraftAccrual = eodRequestDto.stream().filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_ACCRUALS)).findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerOverdraftCapitalization = eodRequestDto.stream().filter(eodTrigger -> eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_CAPITALIZATION)).findFirst().orElse(null);

                        List<CompletableFuture<SendResult<String, Object>>> accrualFutures = new ArrayList<>();

                        List<CompletableFuture<SendResult<String, Object>>> overdraftAccrualFutures = new ArrayList<>();

                        List<LoanModel> disbursedLoans = null;

                        if (eodRunTriggerLoanAccrual != null) {
                                disbursedLoans = loanRepository.findAllByStatus(LoanStatus.DISBURSED);
                                int counter = 0;
                                for (LoanModel disbursedLoan : disbursedLoans) {
                                        counter++;
                                        boolean isLast = false;

                                        if (counter == disbursedLoans.size() - 1) {
                                                isLast = true;
                                        }
                                        CompletableFuture<SendResult<String, Object>> future = kafkaProducer.sendEODMessage(propConfigs.getLoanAccrualTopic(), objectMapper.convertValue(disbursedLoan, LoanModel.class), isLast, eodRunTriggerLoanAccrual);

                                        accrualFutures.add(future);
                                }
                        }

                        if (eodRunTriggerOverdraftAccrual != null) {
                                int counter = 0;
                                List<OverdraftContractModel> activeOverdraftContracts = overdraftContractRepository.findAllByStatus(OverdraftContractStatus.ACTIVE);

                                for (OverdraftContractModel activeOverdraftContract : activeOverdraftContracts) {
                                        counter++;
                                        boolean isLast = false;

                                        if (counter == activeOverdraftContracts.size() - 1) {
                                                isLast = true;
                                        }

                                        CompletableFuture<SendResult<String, Object>> future = kafkaProducer.sendEODMessage(propConfigs.getOverdraftAccrualTopic(), activeOverdraftContract, isLast, eodRunTriggerOverdraftAccrual);

                                        overdraftAccrualFutures.add(future);
                                }

                        }

                        // Publish EOD events to Kafka topics
                        if (eodRunTriggerLoanRepayment != null) {
                                if (eodRunTriggerLoanAccrual != null) {
                                        CompletableFuture<Void> allOf = CompletableFuture.allOf(accrualFutures.toArray(new CompletableFuture[0]));

                                        allOf.join();
                                }
                                List<LoanRepaymentScheduleModel> loansDueForRepayments = loanRepaymentScheduleRepository.findAllUnpaidSchedules();

                                Map<UUID, List<LoanRepaymentScheduleModel>> dueLoanRepaymentsByLoanId = loansDueForRepayments.stream().collect(Collectors.groupingBy(LoanRepaymentScheduleModel::getLoanId, Collectors.collectingAndThen(Collectors.toList(), list -> list.stream().sorted(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate)).collect(Collectors.toList()))));

                                int counter = 0;

                                for (Map.Entry<UUID, List<LoanRepaymentScheduleModel>> dueLoanRepaymentByLoanId : dueLoanRepaymentsByLoanId.entrySet()) {
                                        counter++;
                                        boolean isLast = false;

                                        if (counter == dueLoanRepaymentsByLoanId.size() - 1) {
                                                isLast = true;
                                        }
                                        kafkaProducer.sendEODMessage(propConfigs.getLoanRepaymentTopic(), dueLoanRepaymentByLoanId.getValue(), isLast, eodRunTriggerLoanRepayment);


                                }
                        }

                        if (eodRunTriggerOverdraftCapitalization != null) {
                                if (eodRunTriggerOverdraftAccrual != null) {
                                        CompletableFuture<Void> allOf = CompletableFuture.allOf(overdraftAccrualFutures.toArray(new CompletableFuture[0]));

                                        allOf.join();
                                }
                                List<OverdraftContractModel> activeOverdraftContracts = overdraftContractRepository.findAllByStatus(OverdraftContractStatus.ACTIVE);

                                int counter = 0;
                                for (OverdraftContractModel activeOverdraftContract : activeOverdraftContracts) {
                                        counter++;
                                        boolean isLast = false;

                                        if (counter == activeOverdraftContracts.size() - 1) {
                                                isLast = true;
                                        }

                                        kafkaProducer.sendEODMessage(propConfigs.getOverdraftCapitalizationTopic(), activeOverdraftContract, isLast, eodRunTriggerOverdraftCapitalization);
                                }
                        }

                        // run loan performance classification for all loans after all processes
                        if (disbursedLoans != null) {
                                disbursedLoans.forEach(loan -> commonUtil.loanPerformance(loan, eodRequestDto.get(0).getCoreBankingDate()));
                        }

                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "run-eod-service", changedFields.toString(), auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), auditMetaInfoDto.getLoanEntryInformation(), auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProductName(), null, null, httpServletRequest);

                } catch (Exception ex) {
                        log.error("Error executing EodService | runEODService | {}", CommonUtil.getStackTraceAsString(ex, 4));
                }
        }

        private void processScheduledDisbursement(Map<String, String> loanMap, HttpServletRequest httpServletRequest, AuditMetaInfoDto auditMetaInfoDto) {
                loanRequestRepository.findAllByStatusInAndLoanTypeNameIn(Arrays.asList(LoanStatus.APPROVED), Arrays.asList(LoanTypesEnum.CORPORATE.name(), LoanTypesEnum.INDIVIDUAL.name())).stream().filter(CommonUtil::hasAnyDueDisbursement).forEach(loanRequest -> {
                        log.info("Processing Loan disbursement for Loan Request ID [" + loanRequest.getRequestId() + "]");
                        try {
                                Collection<LoanTranchModel> loanDisbursements = loanTranchRepository.findAllByRequestId(loanRequest.getRequestId());
                                loanDisbursementService.disburseLoanToCustomer(loanRequest, loanDisbursements, loanMap, auditMetaInfoDto);
                        } catch (Exception e) {
                                log.error("EodActivitiesService | Error disbursing loan for Loan Request ID [" + loanRequest.getLoanId() + "]", e);
                                return;
                        }
                });
        }

        /// ////////////////////////////////////////////////////////////////////////////////////////////////

        public void interestAccrualOnDisbursment(LoanModel loan, String accessToken) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());
                loanRepaymentSchedule.forEach(schedule -> {
                        schedule.setInterestAccrued(schedule.getInterest());
                        loanRepaymentScheduleRepository.save(schedule);

                        try {
                                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());
                                Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntries(), AccountEventEnum.InterestAccrual);

                                accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                        if (ledger.getType().equalsIgnoreCase("Debit")) {
                                                DebitEntries debitEntry = DebitEntries.builder().debitAccountNumber(ledger.getAccountNumber()).debitNarration("Interest Accrual - Loan " + loan.getProductName() + " - Loan Ref " + loan.getLoanAccount()).debitAmount(schedule.getInterestAccrued()).build();

                                                debitEntries.add(debitEntry);
                                        } else {
                                                CreditEntries creditEntry = CreditEntries.builder().creditAccountNumber(ledger.getAccountNumber()).creditNarration("Interest Accrual - Loan " + loan.getProductName() + " - Loan Ref " + loan.getLoanAccount()).creditAmount(roundBigDecimalAmount(schedule.getInterest())).build();

                                                creditEntries.add(creditEntry);
                                        }

                                });

                                TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder().requestId(UUID.randomUUID().toString()).initiatedBy(loan.getCreatedBy()).approvedBy(loan.getReviewedBy()).transactionCategory(TRANSACTION_CATEGORY).loanContractId(loan.getLoanId().toString()).transactionSource(TRANSACTION_SOURCE).transactionSubSource(TRANSACTION_SUBSOURCE).initiatedByBranchCode(loan.getInitiatorBranch()).approvedByBranchCode(loan.getReviewerBranch()).thirdPartySource(SYSTEM_NAME).currencyCode(loan.getCurrency()).approvedDate(getUTCDateTimeStamp()).initiatedDate(getUTCDateTimeStamp()).valueDate(getUTCDateTimeStamp()).loanContractId(loan.getLoanAccount()).isFuture(false).isCrossCurrency(false).channelId(CHANNEL_ID).creditEntries(creditEntries).debitEntries(debitEntries).build();

                                // Post Journal accrued to customer account
                                journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
                                log.info("EodActivitiesService | Interest accured on disbusment journal posted | ", journalResponseStatus.getJournal_response_body());
                        } catch (Exception e) {
                                log.error("Error processing payment", e);
                                return;
                        }
                });
        }
}
