package com.bazaratech.seabaas.services;


import com.bazaratech.seabaas.client.eod.ActivityLogging.EODActivityLoggingClient;
import com.bazaratech.seabaas.client.eod.EndofCycleNotification.EODActivityEndNotificationClient;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.*;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.LoanAccrualException;
import com.bazaratech.seabaas.model.lms.*;
import com.bazaratech.seabaas.repository.lms.*;
import com.bazaratech.seabaas.services.model.AccrualTransactionProcessingResult;
import com.bazaratech.seabaas.services.model.InterestAccrualResult;
import com.bazaratech.seabaas.services.model.PenaltyAccrualResult;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.common.util.StringUtils;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import static com.bazaratech.seabaas.util.Constants.EOC_KAFKA_TOPIC;
import static com.bazaratech.seabaas.util.Constants.EOD_CUSTOMER_LOAN_ACCRUALS;
import static com.bazaratech.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static com.bazaratech.seabaas.util.Constants.SYSTEM_NAME;
import static com.bazaratech.seabaas.util.Constants.TRANSACTION_CATEGORY_SYSTEM;
import static com.bazaratech.seabaas.util.Constants.TRANSACTION_SOURCE;
import static com.bazaratech.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStampAt2AM;

@Service
public class EodInterestAndPenalAccrualService {

    @Autowired
    private LoggerUtil log;
    public static final double ACCRUAL_FLOOR_THRESHOLD = 0.004;
    private static final long DEFAULT_GRACE_PERIOD_DAYS = 7;

    private static final String DEFAULT_CURRENCY = "NGN";
    private final String CHANNEL_ID = "EOC_001";

    private final LoanRepository loanRepository;
    private final EODAccrualRecordRepository eodAccrualRecordRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final EODActivityLoggingClient eodActivityLoggingClient;
    private final CommonUtil commonUtil;
    private final EODActivityEndNotificationClient eoDActivityEndNotificationClient;
    private final KafkaProducerService kafkaProducer;
    private final EODPenaltyRecordRepository eodPenaltyRecordRepository;
    private final LoanDisbursementService loanDisbursementService;
    private final ProductRepository productRepository;
    private final PenaltyRepository penaltyRepository;
    private final AccountEntryRepository accountEntryRepository;
    private final AccountEntryLedgerRepository accountEntryLedgerRepository;
    private final ObjectMapper objectMapper;


    int loansForInterestAccrualCount = 0;
    int totalInterestAccrualProcessedCount = 0;
    int totalInterestAccrualSuccessCount = 0;
    int totalInterestAccrualFailedCount = 0;
    int totalInterestAccrualSkippedCount = 0;
    private static int totalNumberOfDays = 360;


    public EodInterestAndPenalAccrualService(LoanRepository loanRepository, EODAccrualRecordRepository eodAccrualRecordRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, EODActivityLoggingClient eodActivityLoggingClient, CommonUtil commonUtil, EODActivityEndNotificationClient eoDActivityEndNotificationClient, KafkaProducerService kafkaProducer, EODPenaltyRecordRepository eodPenaltyRecordRepository, LoanDisbursementService loanDisbursementService, ProductRepository productRepository, PenaltyRepository penaltyRepository, AccountEntryRepository accountEntryRepository, AccountEntryLedgerRepository accountEntryLedgerRepository, ObjectMapper objectMapper) {
        this.loanRepository = loanRepository;
        this.eodAccrualRecordRepository = eodAccrualRecordRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.eodActivityLoggingClient = eodActivityLoggingClient;
        this.commonUtil = commonUtil;
        this.eoDActivityEndNotificationClient = eoDActivityEndNotificationClient;
        this.kafkaProducer = kafkaProducer;
        this.eodPenaltyRecordRepository = eodPenaltyRecordRepository;
        this.loanDisbursementService = loanDisbursementService;
        this.productRepository = productRepository;
        this.penaltyRepository = penaltyRepository;
        this.accountEntryRepository = accountEntryRepository;
        this.accountEntryLedgerRepository = accountEntryLedgerRepository;
        this.objectMapper = objectMapper;
    }

    @Async
    public CompletableFuture<String> processEODAccrualInterest(List<EODRunTriggerDto> eodRequestDto) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (eodRequestDto == null || eodRequestDto.isEmpty()) {
                    log.warn("EOD request DTO list is null or empty. Nothing to process.");
                    return "No EOD requests";
                }

                EODRunTriggerDto triggerDto = eodRequestDto.get(0);
                String loanId = triggerDto.getLoanId();

                int page = 0;
                int batchSize = 100;

                while (true) {
                    Pageable pageable = PageRequest.of(page, batchSize);

                    Page<LoanModel> loanPage;
                    // Check if loanId is non-null AND not an empty string
                    if (loanId != null && !loanId.trim().isEmpty()) {
                        loanPage = loanRepository.findAllByStatusAndIdPaginated(
                                LoanStatus.DISBURSED,
                                UUID.fromString(loanId),
                                pageable
                        );
                    } else {
                        loanPage = loanRepository.findAllByStatusPaginated(
                                LoanStatus.DISBURSED,
                                pageable
                        );
                    }

                    log.info("Processing page number: {}", page + 1);

                    if (loanPage == null || loanPage.isEmpty()) {
                        log.info("No more loan records to process. Exiting pagination loop.");
                        break;
                    }

                    processAccrualInterest(
                            triggerDto,
                            loanPage.getTotalElements(),
                            loanPage.getContent()
                    );

                    page++;
                    if (!loanPage.hasNext()) {
                        log.info("No more pages available. Stopping pagination.");
                        break;
                    }
                }

                return "Accrual interest processing completed.";
            } catch (Exception ex) {
                log.error("Error processing EOD accrual interest: ", ex);
                return "Error occurred: " + ex.getMessage();
            }
        });
    }

    public EODLogDataDto initializeEODActivityLogging(EODRunTriggerDto eodRunTriggerDto, long totalCount, String activityName) {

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
        eodLogDataDtoTemplate.setTotalCount((int) totalCount);
        eodLogDataDtoTemplate.setSortCode(eodRunTriggerDto.getSortCode());
        eodLogDataDtoTemplate.setCoreBankingDate(eodRunTriggerDto.getCoreBankingDate());
        eodLogDataDtoTemplate.setCobDate(eodRunTriggerDto.getCobDate());
        eodLogDataDtoTemplate.setRetry(eodRunTriggerDto.isRetry());

        eodLogDataDtoTemplate.setActivityId(eodRunTriggerDto.getActivityId());
        eodLogDataDtoTemplate.setActivityName(activityName);

        List<EODLogDataDto> eodLogDataDtos = new ArrayList<>();

        // Log EOD session start
        EODLogDataDto eodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);

        eodLogDataDto.setActivityStatus("Initiated");
        eodLogDataDto.setLogMessage(String.format("Initiated %s EOD Process", activityName));
        eodLogDataDto.setTimeStamp(LocalDateTime.now());

        // If total count is zero then flag will return false
        logEODActivity(eodLogDataDto, totalCount == 0);

        return eodLogDataDtoTemplate;

    }


    private void processAccrualInterest(EODRunTriggerDto eodRunTriggerDto, long loansForInterestAccrualCount, List<LoanModel> loanModels) {
        EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto, loansForInterestAccrualCount, EOD_CUSTOMER_LOAN_ACCRUALS);
        EODLogDataDto eodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);

        for (LoanModel loan : loanModels) {
            log.info("processing load id {}", loan.getLoanId());

            List<LoanRepaymentScheduleModel> loanRepaymentSchedules = loanRepaymentScheduleRepository.findAllUnpaidSchedulesIncludeNotDueAndPartiallyPaidByLoanId(loan.getLoanId());
            log.info("Fetch loanRepaymentSchedules: count {} loanID {}", loanRepaymentSchedules.size(), loan.getLoanId());
            if (!loanRepaymentSchedules.isEmpty() && loanRepaymentSchedules.stream().anyMatch(schedule -> schedule.getScheduleStartDate() == null)) {
                updateLoanScheduleStartDates(loan, loanRepaymentSchedules);
            }
            if (!loanRepaymentSchedules.isEmpty() && loanRepaymentSchedules.stream().allMatch(schedule -> LoanRepaymentStatus.PAID.equals(schedule.getPaymentStatus()))) {
                commonUtil.closePaidOffLoans(loan.getLoanId(), loan.getLoanAccount());
            }

            processInterestAccrued(loan, loanRepaymentSchedules, eodLogDataDtoTemplate);
            processLoanRepaymentScheduleAndPenalty(loan, loanRepaymentSchedules, eodRunTriggerDto, eodLogDataDtoTemplate);
        }
    }



    private void processInterestAccrued(LoanModel loan, List<LoanRepaymentScheduleModel> loanRepaymentSchedules, EODLogDataDto eodLogDataDtoTemplate) {
        List<InterestAccrualResult> interestAccrualResults = new ArrayList<>();
        try {
            boolean exists = eodAccrualRecordRepository.existsByLoanIdAndAccrualDate(loan.getLoanId(), eodLogDataDtoTemplate.getCobDate());
            log.info("eodAccrualRecordRepository.existsByLoanIdAndAccrualDate" + String.valueOf(exists));
            if (!exists) {
                InterestAccrualResult interestAccrualResult = calculateInterestAccruedPerContract(loan, loanRepaymentSchedules, false, eodLogDataDtoTemplate);
                if (interestAccrualResult != null && interestAccrualResult.getEodLogDataDto() != null) {
                    if (EODStatusEnum.Failed.name().equals(eodLogDataDtoTemplate.getActivityStatus())) {
                        totalInterestAccrualFailedCount += 1;
                    } else {
                        totalInterestAccrualSuccessCount += 1;
                    }
                    eodLogDataDtoTemplate.setHasActivityRunEnded(false);
                    eodLogDataDtoTemplate.setTimeStamp(LocalDateTime.now());
                    interestAccrualResults.add(interestAccrualResult);
//                    postInterestAccrualForProduct(loan, eodRunTriggerDto, interestAccrualResults);
                }
            } else {
                log.info("Skipping duplicate interest accrual for loan {} on date {}", loan.getLoanId(), eodLogDataDtoTemplate.getCobDate());
            }

        } catch (Exception e) {
            log.error("Error executing EODInterestAccrualService | Error processing accrual for loan %s | {} | {}", loan.getLoanAccount(), CommonUtil.getStackTraceAsString(e, 4));
            BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDtoTemplate);
            EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).reasonForFailure(String.format("Error processing accrual for loan %s | %s", loan.getLoanAccount(), CommonUtil.getStackTraceAsString(e, 4))).build();
            eodLogDataDtoTemplate.setLogObjects(List.of(eodLogObjectDto));
            totalInterestAccrualFailedCount += 1;
            eodLogDataDtoTemplate.setTotalFailed(1);
            eodLogDataDtoTemplate.setHasActivityRunEnded(false);
            eodLogDataDtoTemplate.setTimeStamp(LocalDateTime.now());
            logEODActivity(eodLogDataDtoTemplate, false);

        } finally {
            totalInterestAccrualProcessedCount += 1;
        }
    }


    private void processLoanRepaymentScheduleAndPenalty(LoanModel loan, List<LoanRepaymentScheduleModel> loanRepaymentSchedules, EODRunTriggerDto eodEODRunTriggerDto, EODLogDataDto eodLogDataDtoTemplate) {
        List<PenaltyAccrualResult> penaltyAccrualResults = new ArrayList<>();
        loanRepaymentSchedules.forEach(schedule -> {
            EODLogDataDto penaltyEodLogDataDto = null;
            try {
                if (schedule.getGracePeriod() == null) {
                    //If grace period not set (for migration loans) assume a default of 7 days from due date
                    schedule.setGracePeriod(schedule.getDueDate().plusDays(DEFAULT_GRACE_PERIOD_DAYS));
                }

                if (LoanRepaymentPattern.BULLET.equals(loan.getRepaymentPattern()) && BulletType.NO_REPAYMENT.equals(loan.getBulletType()) && (schedule.getDueDate().isBefore(eodLogDataDtoTemplate.getCobDate()) || schedule.getDueDate().equals(eodLogDataDtoTemplate.getCobDate())) && (schedule.getPrincipal().add(Optional.ofNullable(schedule.getInterest()).orElse(BigDecimal.ZERO))).compareTo(BigDecimal.ZERO) == 0) {

                    schedule.setPaymentStatus(LoanRepaymentStatus.PAID);
                    loanRepaymentScheduleRepository.save(schedule);

                    log.info("EodActivitiesService | SCHEDULE SET TO PAID FOR BULLET LOAN | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");

                } else {

                    if ((schedule.getDueDate().isBefore(eodLogDataDtoTemplate.getCobDate()) || schedule.getDueDate().equals(eodLogDataDtoTemplate.getCobDate())) && schedule.getGracePeriod().isAfter(eodLogDataDtoTemplate.getCobDate())) {

                        schedule.setPaymentStatus(LoanRepaymentStatus.DUE);
                        loanRepaymentScheduleRepository.save(schedule);

                        log.info("EodActivitiesService | SCHEDULE SET TO DUE | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");

                    } else if (schedule.getGracePeriod().isBefore(eodLogDataDtoTemplate.getCobDate())) {

                        schedule.setPaymentStatus(LoanRepaymentStatus.LATE);
                        loanRepaymentScheduleRepository.save(schedule);

                        penaltyEodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);

                        // Check if penalty accrual for this schedule and date already exists
                        if (!eodPenaltyRecordRepository.existsByRepaymentScheduleIdAndAccrualDate(schedule.getId(), eodLogDataDtoTemplate.getCobDate())) {
                            PenaltyAccrualResult penaltyAccrualResult = calculatePenaltiesPerContract(loan, schedule, penaltyEodLogDataDto, false);
                            if (penaltyAccrualResult != null) {
                                penaltyAccrualResults.add(penaltyAccrualResult);
                            }

                            log.info("EodActivitiesService | SCHEDULE SET TO LATE | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");
                        } else {
                            log.info("Skipping duplicate penalty accrual for schedule {} on date {}", schedule.getId(), eodLogDataDtoTemplate.getCobDate());
                        }
                    }
//                    postPenaltyAccrualForProduct(loan, eodEODRunTriggerDto,penaltyAccrualResults);
                }
            } catch (Exception ex) {
                log.error("EodService | Error updating loan schedule status EodService | repayment schedule | {} | {}", schedule.getId(), CommonUtil.getStackTraceAsString(ex, 4));
            }
        });
    }

    @Async
    private void postPenaltyAccrualForProduct(LoanModel loanModel, EODRunTriggerDto eodEODRunTriggerDto, List<PenaltyAccrualResult> penaltyAccrualResults) {

        boolean[] journalPosted = {false};

        try {
            BigDecimal penaltyAccrualForProduct = penaltyAccrualResults.stream().map(PenaltyAccrualResult::getPenaltyAccrualAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);

            Optional<ProductModel> productModel =  productRepository.findById(loanModel.getProductId());


            if (productModel.isPresent() && penaltyAccrualForProduct.compareTo(BigDecimal.ZERO) > 0) {

                JournalResponseStatus response = postPenaltyAccrualJournalForProduct(productModel.get(), penaltyAccrualForProduct, eodEODRunTriggerDto.getCobDate());

                if (response != null && response.is_posting_success()) {

                    journalPosted[0] = true;

                    eodPenaltyRecordRepository.saveAll(penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getEodPenaltyRecordModel).filter(Objects::nonNull).toList());

                    loanRepaymentScheduleRepository.saveAll(penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getLoanRepaymentScheduleModel).filter(Objects::nonNull).toList());

                } else { // Persist failure response
                    eodPenaltyRecordRepository.saveAll(penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getEodPenaltyRecordModel).filter(Objects::nonNull).peek(eodPenaltyRecordModel -> eodPenaltyRecordModel.setStatus(EODStatusEnum.Failed)).toList());
                }
            }
        } catch (Exception ex) {
            eodPenaltyRecordRepository.saveAll(penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getEodPenaltyRecordModel).filter(Objects::nonNull).peek(eodPenaltyRecordModel -> {
                if (journalPosted[0]) {
                    eodPenaltyRecordModel.setStatus(EODStatusEnum.Failed);
                }
            }).toList());
        } finally {
            if (penaltyAccrualResults != null) {
                penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getEodLogDataDto).filter(Objects::nonNull).forEach(eodLogDataDto -> {
                    if (eodLogDataDto != null) {
                        logEODActivity(eodLogDataDto, eodLogDataDto.isHasActivityRunEnded());
                    }
                });
            }
        }
    }


    private JournalResponseStatus postPenaltyAccrualJournalForProduct(ProductModel productModel, BigDecimal penaltyForProduct, LocalDate cobDate) {

        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        try {
//            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntries(), AccountEventEnum.PenaltyAccrual);
            Optional<AccountingEntryModel> accountingEntry =  accountEntryRepository.findByProductIdAndAccountEvent(productModel.getId(), AccountingEntryEvent.PENALTY_ACCRUAL.getValue());

            if (accountingEntry.isPresent()) {
                List<AccountingEntryLedgerModel> accountingEntryLedgerModelList =  accountEntryLedgerRepository.findAllByAccountingEntryId(accountingEntry.get().getId());

                accountingEntryLedgerModelList.forEach(ledger -> {
                    if (ledger.getType().equalsIgnoreCase("DEBIT")) {
                        TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder().debitAccountNumber(ledger.getAccountNumber()).debitNarration("Penalty Accrual - Loan Product " + productModel.getName()).debitAmount(roundBigDecimalAmount(penaltyForProduct)).build();

                        debitEntries.add(debitEntry);
                    } else {
                        TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder().creditAccountNumber(ledger.getAccountNumber()).creditNarration("Penalty Accrual - Loan Product " + productModel.getName()).creditAmount(roundBigDecimalAmount(penaltyForProduct)).build();

                        creditEntries.add(creditEntry);
                    }
                });

                TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder().requestId(UUID.randomUUID().toString()).initiatedBy(SYSTEM_NAME).approvedBy(SYSTEM_NAME).transactionCategory(TRANSACTION_CATEGORY_SYSTEM)
                        // .loanContractId(loan.getLoanId().toString())
                        .transactionSource(TRANSACTION_SOURCE).transactionSubSource(TRANSACTION_SUBSOURCE).initiatedByBranchCode("HQ").approvedByBranchCode("HQ").thirdPartySource(SYSTEM_NAME).currencyCode(productModel.getCurrency()).approvedDate(getUTCDateTimeStampAt2AM()).initiatedDate(getUTCDateTimeStampAt2AM()).valueDate(String.valueOf(cobDate))
                        // .loanContractId(loan.getLoanAccount())
                        .isFuture(false).isCrossCurrency(false).channelId(CHANNEL_ID).creditEntries(creditEntries).debitEntries(debitEntries).build();

                JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
                log.info("EodActivitiesService | Penalty accrual journal posted | ", response);

                return response;
            }
        } catch (Exception e) {
            log.error("EodActivitiesService | Error processing penalty accrual | " + penaltyForProduct + " ", e);

            throw e;
        }
        return null;
    }



    @Async
    private void postInterestAccrualForProduct(LoanModel loanModel, EODRunTriggerDto eodRunTriggerDto,  List<InterestAccrualResult> interestAccrualResults) {
        boolean[] journalPosted = {false};

        try {
            BigDecimal interestAccrualForProduct = interestAccrualResults.stream().filter(result -> result != null && result.getEodAccrualRecordModel() != null && EODStatusEnum.Successful.equals(result.getEodAccrualRecordModel().getStatus())).map(InterestAccrualResult::getInterestAccrualAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            System.out.println("interestAccrualResults response: " + objectMapper.writeValueAsString(interestAccrualResults));
            System.out.println("interestAccrualForProduct response: " + interestAccrualForProduct);

//            ProductResponseDto productResponseDto = inMemoryProductCache.get(productId);

            Optional<ProductModel> productModel =  productRepository.findById(loanModel.getProductId());


            System.out.println("productResponseDto response: " + objectMapper.writeValueAsString(productModel));



            if (productModel.isPresent() && interestAccrualForProduct.compareTo(BigDecimal.ZERO) > 0) {

                AccrualTransactionProcessingResult response = postInterestAccrualJournalPerProduct(interestAccrualForProduct, productModel.get(), eodRunTriggerDto.getCobDate());

                System.out.println("AccrualTransactionProcessingResult response: " + objectMapper.writeValueAsString(response));

                if (response.getJournalResponseStatus() != null && response.getJournalResponseStatus().is_posting_success()) {

                    journalPosted[0] = true;

                    loanRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getLoan).filter(Objects::nonNull).toList());

                    eodAccrualRecordRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getEodAccrualRecordModel).filter(Objects::nonNull).toList());


                    loanRepaymentScheduleRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getLoanRepaymentScheduleModel).filter(Objects::nonNull).toList());

                } else {
                    System.out.println("==================running else================");

                    // Persist failure response
                    eodAccrualRecordRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getEodAccrualRecordModel).filter(Objects::nonNull).peek(eodAccrualRecordModel -> {
                        if (!journalPosted[0]) {
                            eodAccrualRecordModel.setStatus(EODStatusEnum.Failed);
                        }
                        eodAccrualRecordModel.setDescription(eodAccrualRecordModel.getDescription() + " " + response.getJournalResponseStatus());
                    }).toList());

                }
            }

        } catch (Exception ex) {

            System.out.println("==================================" + ex.getMessage());
            eodAccrualRecordRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getEodAccrualRecordModel).filter(Objects::nonNull).peek(eodAccrualRecordModel -> {
                if (!journalPosted[0]) {
                    eodAccrualRecordModel.setStatus(EODStatusEnum.Failed);
                }
                eodAccrualRecordModel.setDescription(eodAccrualRecordModel.getDescription() + " " + CommonUtil.getStackTraceAsString(ex, 100));
            }).toList());
        } finally {
            System.out.println("==================running finally================");

            if (interestAccrualResults != null) {
                interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getEodLogDataDto).filter(Objects::nonNull).forEach(eodLogDataDto -> {
                    if (eodLogDataDto != null) {
                        logEODActivity(eodLogDataDto, eodLogDataDto.isHasActivityRunEnded());
                    }
                });
            }
        }

    }


    public InterestAccrualResult calculateInterestAccruedPerContract(LoanModel loan, List<LoanRepaymentScheduleModel> schedulesForLoan, Boolean executorIsLast, EODLogDataDto eodLogDataDto) {

        StringBuilder eodMessage = new StringBuilder();
        String eodStatus = null;
        BigDecimal totalInterestAccrued = BigDecimal.ZERO;
        ProductResponseDto productResponseDto = null;
        EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
        try {
            // calculate interest accured for the day
            log.info("EodActivitiesService | calculating Interest accrued for loan | Loan ID: {}", loan.getLoanId());

            EODAccrualRecordModel accrualRecordModel = eodAccrualRecordRepository.findLastSuccessfulEODAccrual(loan.getLoanId()).stream().findFirst().orElse(null);
            LocalDate accrualStartDate = accrualRecordModel != null ? accrualRecordModel.getAccrualDate() : loan.getLastEodDate() != null ? loan.getLastEodDate() : loan.getDisburseDate().toLocalDateTime().toLocalDate();
            LocalDate accrualDate = eodLogDataDto.getCobDate();
            Long daysToAccrue = Math.max(ChronoUnit.DAYS.between(accrualStartDate, accrualDate), 1);
            if ((accrualDate.isBefore(accrualStartDate) || accrualDate.equals(accrualStartDate))) {
                return skipEODAccrualAlreadySuccessfulInBatch(loan, eodLogDataDto, eodMessage);
            }

            Set<LoanRepaymentStatus> allowedStatuses = Set.of(LoanRepaymentStatus.LATE, LoanRepaymentStatus.NOT_DUE, LoanRepaymentStatus.PARTIALLY_PAID);
            List<LoanRepaymentScheduleModel> loanSchedulesForAccrual = schedulesForLoan.stream().filter(schedule -> schedule.getScheduleStartDate().isBefore(eodLogDataDto.getCobDate()) && allowedStatuses.contains(schedule.getPaymentStatus())).toList();
            LoanRepaymentScheduleModel lastSchedule = !schedulesForLoan.isEmpty() ? schedulesForLoan.get(schedulesForLoan.size() - 1) : null;
            boolean accrueOnLastScheule = false;
            if (lastSchedule == null) {
                log.info("EodActivitiesService | failed : {} | Loan repayment schedule not found", loan.getLoanAccount());
                return unableToAccrueScheduleNotFound(loan, eodLogDataDto, eodMessage);

            } else {
                // check if loan is a bullet repayment type
                if (LoanRepaymentPattern.BULLET.equals(loan.getRepaymentPattern())) {
                    switch (loan.getBulletType()) {
                        case PRINCIPAL_REPAYMENT:
                            accrueOnLastScheule = false;
                            break;
                        case INTEREST_REPAYMENT:
                            accrueOnLastScheule = true;
                            break;
                        case NO_REPAYMENT:
                            accrueOnLastScheule = true;
                            break;
                    }

                }

            }

            if (accrueOnLastScheule) {
                loanSchedulesForAccrual = loanSchedulesForAccrual.stream().filter(schedule -> schedule.getId().equals(lastSchedule.getId())).toList();
            }

            // Let's send log activity even for mature loans where no additional accrual is
            // required.
            if (loanSchedulesForAccrual.isEmpty()) {
                //Should not accrue for loans this should be logging penalty events

                return null;//skipEODAccrualForMatureLoansInBatch(loan, eodLogDataDto, eodMessage);

            }

            for (LoanRepaymentScheduleModel scheduleForAccrual : loanSchedulesForAccrual) {

                try {
                    // check how many days between the last successful accrual and the current date
                    // are covered in the gap between the schedule start date and the due date
                    LocalDate maxStart = accrualStartDate.isAfter(scheduleForAccrual.getScheduleStartDate()) ? accrualStartDate : scheduleForAccrual.getScheduleStartDate();
                    LocalDate minEnd = accrualDate.isBefore(scheduleForAccrual.getDueDate()) ? accrualDate : scheduleForAccrual.getDueDate();

                    if (maxStart.isAfter(minEnd)) {
                        return skipEODAccrualAlreadySuccessfulInBatch(loan, eodLogDataDto, eodMessage);
                    } else {
                        daysToAccrue = Math.max(ChronoUnit.DAYS.between(maxStart, minEnd), 1);
                    }

                    int scheduleDays = Math.toIntExact(ChronoUnit.DAYS.between(scheduleForAccrual.getScheduleStartDate(), scheduleForAccrual.getDueDate()));
                    // Calculate interest accrued for the day
//                    BigDecimal singleDayInterest = scheduleForAccrual.getInterest().divide(BigDecimal.valueOf(scheduleDays), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_DOWN);
//
//                    // If interest accrued is greater than Zero, post the journal and update the
//                    // loan repayment schedule
//                    BigDecimal totalInterestAccruedw = CommonUtil.roundBigDecimalAmount(singleDayInterest.multiply(BigDecimal.valueOf(daysToAccrue)));


                    if (loan.getCurrency().equalsIgnoreCase(DEFAULT_CURRENCY)) {
                        totalNumberOfDays = Year.isLeap(Year.now().getValue()) ? 366 : 365;
                    }
                    BigDecimal outstandingPrincipal = scheduleForAccrual.getPrincipal().subtract(scheduleForAccrual.getPrincipalPaid() != null ? scheduleForAccrual.getPrincipalPaid() : BigDecimal.ZERO);
                    totalInterestAccrued = totalInterestAccrued.add(scheduleForAccrual.getInterest().multiply(outstandingPrincipal).multiply(BigDecimal.valueOf(daysToAccrue)).divide(BigDecimal.valueOf(totalNumberOfDays), 10, RoundingMode.HALF_DOWN).setScale(2, RoundingMode.HALF_DOWN));

                    BigDecimal finalAccruedInterest = totalInterestAccrued;
                    BigDecimal currentAccruedInterest = scheduleForAccrual.getInterestAccrued() != null ? scheduleForAccrual.getInterestAccrued() : BigDecimal.ZERO;

                    if ((totalInterestAccrued.add(currentAccruedInterest)).compareTo(scheduleForAccrual.getInterest()) >= 0) {

                        finalAccruedInterest = scheduleForAccrual.getInterest().subtract(currentAccruedInterest);
                    }

                    finalAccruedInterest = finalAccruedInterest.compareTo(BigDecimal.ZERO) > 0 ? finalAccruedInterest : BigDecimal.ZERO;
                    String successMessageLog = String.format("Eod Interest Accrual Service | accrual processed | Loan ID: %s | Interest Accrued: %.2f  | Days to Accrue: %s | Principal Amount: %.2f | Interest rate %.6f | repayment schedule %s", loan.getLoanAccount(), finalAccruedInterest, daysToAccrue, loan.getPrincipal(), loan.getInterestRate(), scheduleForAccrual.getId());
                    // EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
                    eodAccrualRecord.setLoanId(loan.getLoanId());
                    eodAccrualRecord.setRepaymentScheduleId(scheduleForAccrual.getId());
                    eodAccrualRecord.setAccrualDate(accrualDate);
                    eodAccrualRecord.setAmount(finalAccruedInterest);
                    eodAccrualRecord.setStatus(EODStatusEnum.Successful);
                    eodAccrualRecord.setDescription(successMessageLog);
                    eodAccrualRecordRepository.save(eodAccrualRecord);

                    eodLogDataDto.setActivityStatus(eodStatus);
                    eodLogDataDto.setLogMessage(eodMessage.append("\n").append(successMessageLog).toString());
                    eodLogDataDto.setTotalSuccessful(1);
                    EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(finalAccruedInterest).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).repaymentScheduleId(scheduleForAccrual.getId().toString()).build();
                    eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                    // Capture last successful accrual run date
                    loan.setLastEodDate(accrualDate);
                    // loanRepository.save(loan);

                    scheduleForAccrual.setInterestAccrued(scheduleForAccrual.getInterestAccrued() != null ? scheduleForAccrual.getInterestAccrued().add(finalAccruedInterest) : finalAccruedInterest);

                    return InterestAccrualResult.builder().interestAccrualAmount(finalAccruedInterest).eodLogDataDto(eodLogDataDto).eodAccrualRecordModel(eodAccrualRecord).loanRepaymentScheduleModel(scheduleForAccrual).loan(loan).build();

                    // loanRepaymentScheduleRepository.save(scheduleForAccrual);

                } catch (Exception e) {
                    log.error("Error accruing loans", e);
                    log.error("EodActivitiesService | Error processsing interest accrual for loan ID [" + loan.getLoanId() + "]", e);

                    // EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
                    eodAccrualRecord.setLoanId(loan.getLoanId());
                    if (scheduleForAccrual != null) {
                        eodAccrualRecord.setRepaymentScheduleId(scheduleForAccrual.getId());
                    }
                    eodAccrualRecord.setAccrualDate(eodLogDataDto.getCobDate());
                    eodAccrualRecord.setAmount(totalInterestAccrued);
                    eodAccrualRecord.setStatus(EODStatusEnum.Failed);
                    eodAccrualRecord.setDescription("Failed to accrue interest for loan ID [" + loan.getLoanId() + "]" + CommonUtil.getStackTraceAsString(e, 100));
                    eodAccrualRecordRepository.save(eodAccrualRecord);

                    eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                    eodLogDataDto.setLogMessage(eodMessage.append(String.format("EodActivitiesService | accrual processing failed | interest %.2f, on due repayment :%s on loan :%s on loan product :%s", totalInterestAccrued, scheduleForAccrual != null ? scheduleForAccrual.getId() : "", loan.getLoanAccount(), productResponseDto != null ? productResponseDto.getResponseData().getName() : "")).toString());
                    eodLogDataDto.setTotalFailed(1);

                    EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(totalInterestAccrued).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).reasonForFailure("Failed to accrue interest for loan ID [" + loan.getLoanAccount() + "]" + " On loan product: " + CommonUtil.getStackTraceAsString(e, 4)).build();

                    eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                    eodLogDataDto.setHasActivityRunEnded(executorIsLast);
                    eodLogDataDto.setTimeStamp(LocalDateTime.now());

                    return InterestAccrualResult.builder().eodAccrualRecordModel(eodAccrualRecord).eodLogDataDto(eodLogDataDto).build();
                }

            }

        } catch (Exception e) {
            log.error("Error accruing loans", e);

            log.error("EodActivitiesService | Error processsing interest accrual for loan ID [" + loan.getLoanId() + "]", e);

            eodAccrualRecord.setLoanId(loan.getLoanId());
            eodAccrualRecord.setRepaymentScheduleId(null);
            eodAccrualRecord.setAccrualDate(eodLogDataDto.getCobDate());
            eodAccrualRecord.setAmount(totalInterestAccrued);
            eodAccrualRecord.setStatus(EODStatusEnum.Failed);
            eodAccrualRecord.setDescription("Failed to accrue interest for loan ID [" + loan.getLoanId() + "]" + CommonUtil.getStackTraceAsString(e, 100));
            eodAccrualRecordRepository.save(eodAccrualRecord);

            eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
            eodLogDataDto.setLogMessage(eodMessage.append(String.format("EodActivitiesService | accrual processing failed") + CommonUtil.getStackTraceAsString(e, 100)).toString());
            eodLogDataDto.setTotalFailed(1);

            EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(totalInterestAccrued).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).reasonForFailure("Failed to accrue interest for loan ID [" + loan.getLoanAccount() + "]" + " On loan product: " + CommonUtil.getStackTraceAsString(e, 4)).build();

            eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

            eodLogDataDto.setHasActivityRunEnded(executorIsLast);
            eodLogDataDto.setTimeStamp(LocalDateTime.now());

            return InterestAccrualResult.builder().eodAccrualRecordModel(eodAccrualRecord).eodLogDataDto(eodLogDataDto).build();

        }
        return InterestAccrualResult.builder().eodAccrualRecordModel(eodAccrualRecord).eodLogDataDto(eodLogDataDto).build();
    }

    private static InterestAccrualResult unableToAccrueScheduleNotFound(LoanModel loan, EODLogDataDto eodLogDataDto, StringBuilder eodMessage) {


        eodMessage.append(String.format("EodActivitiesService | Unable to process interest accrual | No repayment schedule found for Loan id %s", loan.getLoanAccount()));

        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).build();
        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
        eodLogDataDto.setLogMessage(String.format("EodActivitiesService | Unable to process interest accrual | No repayment schedule found for Loan id %s", loan.getLoanAccount()));
        eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
        eodLogDataDto.setTotalFailed(1);

        return InterestAccrualResult.builder().eodLogDataDto(eodLogDataDto).build();
    }

    @NotNull
    private static InterestAccrualResult skipEODAccrualAlreadySuccessfulInBatch(LoanModel loan, EODLogDataDto eodLogDataDto, StringBuilder eodMessage) {
        String eodStatus;
        eodStatus = EODStatusEnum.Successful.name();
        eodMessage.append(String.format("\nEodActivitiesService | Skipping | Interest accrual for loan :%s already Successfully processed", loan.getLoanAccount()));

        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).build();
        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
        eodLogDataDto.setLogMessage(String.format("EodActivitiesService | Skipping |  Interest accrual for loan :%s already Successfully processed", loan.getLoanAccount()));
        eodLogDataDto.setTotalSuccessful(1);
        eodLogDataDto.setActivityStatus(eodStatus);
        eodLogDataDto.setLogMessage(eodMessage.toString());

        return InterestAccrualResult.builder().eodLogDataDto(eodLogDataDto).build();
    }


    private PenaltyAccrualResult calculatePenaltiesPerContract(LoanModel loan, LoanRepaymentScheduleModel schedule, EODLogDataDto penaltyEodLogDataDto, boolean executorIsLast) {

        try {

//            ProductResponseDto productResponseDto = null;

            Optional<ProductModel> productModel = productRepository.findById(loan.getLoanId());
            Optional<ChargeAndTax> penaltyModel = penaltyRepository.findById(loan.getLoanId());
            if (productModel.get().isHasPenalty()) {
                log.info("EodActivitiesService | CALCULATING LATE PENALTIES | LOAN ID [" + loan.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");

                EODPenaltyRecordModel penaltyAccrualRecordModel = eodPenaltyRecordRepository.findLastSuccessfulEODAccrual(loan.getLoanId()).stream().findFirst().orElse(null);

                LocalDate penaltyStartDate = schedule.getGracePeriod() != null ? schedule.getGracePeriod() : schedule.getDueDate().plusDays(DEFAULT_GRACE_PERIOD_DAYS);
                LocalDate penaltyAccrualStartDate = penaltyAccrualRecordModel != null ? penaltyAccrualRecordModel.getAccrualDate().plusDays(1) : penaltyStartDate.plusDays(1);

                //Avoid negative interest accrual
                if (penaltyEodLogDataDto.getCobDate().isBefore(penaltyAccrualStartDate)) {
                    return null;
                }

                BigDecimal daysPastDue = BigDecimal.valueOf(Math.max(ChronoUnit.DAYS.between(penaltyAccrualStartDate, penaltyEodLogDataDto.getCobDate()), 1));

                BigDecimal oldPenalty = schedule.getPenalty() != null ? schedule.getPenalty() : BigDecimal.ZERO;

                if (productModel.get().isHasPenalty()) {


                    // do not accure penalty if interest rate is zero
                    if (loan.getInterestRate().compareTo(BigDecimal.ZERO) == 0) {
                        String returnMessage = "No Penalty Accrual for loan ID [" + loan.getLoanId() + "], interest rate on account has been zeroed";

                        EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                        penaltyRecord.setLoanId(loan.getLoanId());
                        penaltyRecord.setRepaymentScheduleId(schedule.getId());
                        penaltyRecord.setAccrualDate(penaltyAccrualStartDate);
                        penaltyRecord.setPenalty(BigDecimal.ZERO);
                        penaltyRecord.setStatus(EODStatusEnum.Failed);
                        penaltyRecord.setDescription(returnMessage);

                        eodPenaltyRecordRepository.save(penaltyRecord);

                        penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                        penaltyEodLogDataDto.setLogMessage(returnMessage);
                        penaltyEodLogDataDto.setTotalFailed(1);

                        logEODActivity(penaltyEodLogDataDto, executorIsLast);

                        return null;
                    }

                    BigDecimal outstandingPrincipal = schedule.getPrincipal().subtract(schedule.getPrincipalPaid() != null ? schedule.getPrincipalPaid() : BigDecimal.ZERO);
                    BigDecimal penalRatePenalty = BigDecimal.ZERO;

                    int totalNumberOfDays = loan.getCurrency().equalsIgnoreCase(DEFAULT_CURRENCY) ? (Year.isLeap(Year.now().getValue()) ? 366 : 365) : 360;

                    if (loan.getPenalInterest() != null && !loan.getPenalInterest().equals("DEFAULT") && new BigDecimal(loan.getPenalInterest()).compareTo(BigDecimal.ZERO) > 0) {
                        penalRatePenalty = penalRatePenalty.add(loan.getInterestRate().add(new BigDecimal(loan.getPenalInterest())).multiply(outstandingPrincipal)).multiply(daysPastDue).divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_DOWN).divide(BigDecimal.valueOf(totalNumberOfDays), 2, RoundingMode.HALF_DOWN);

                    } else {

                        penalRatePenalty = penalRatePenalty.add(loan.getInterestRate().add(penaltyModel.get().getInterestRate())).multiply(outstandingPrincipal).multiply(daysPastDue).divide(BigDecimal.valueOf(totalNumberOfDays), 10, RoundingMode.HALF_DOWN).setScale(2, RoundingMode.HALF_DOWN);

                    }

                    schedule.setPenalty(penalRatePenalty.add(oldPenalty));
//                    Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productModel.get().getAccountingEntries(), AccountEventEnum.PenaltyAccrual);

                    String successMessageLog = String.format("Eod Interest Accrual Service | penalty accrual processed | Loan ID: %s | Penalty Accrued: %.2f  | Days to Accrue: %s | Principal Amount: %.2f | Penalty rate %.6f | repayment schedule %s", loan.getLoanAccount(), penalRatePenalty, daysPastDue, loan.getPrincipal(), penalRatePenalty.add(loan.getInterestRate()), schedule.getId());

                    EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                    penaltyRecord.setLoanId(loan.getLoanId());
                    penaltyRecord.setRepaymentScheduleId(schedule.getId());
                    penaltyRecord.setAccrualDate(penaltyAccrualStartDate);
                    penaltyRecord.setPenalty(penalRatePenalty);
                    penaltyRecord.setStatus(EODStatusEnum.Successful);
                    penaltyRecord.setDescription("Successful penalty Accrual for loan ID [" + loan.getLoanId() + "] " + successMessageLog);
                    penaltyRecord.setPenaltyPrincipal(schedule.getPrincipal().subtract(Optional.ofNullable(schedule.getPrincipalPaid()).orElse(BigDecimal.ZERO)));
                    penaltyRecord.setDpd(daysPastDue.intValue());
                    BigDecimal interestRate = penaltyModel.get().getInterestRate();

                    BigDecimal divisor = BigDecimal.valueOf(100 * totalNumberOfDays);
                    BigDecimal penalRate = interestRate.divide(divisor, 10, RoundingMode.HALF_UP);
                    penaltyRecord.setPenalRate(penalRate);

                    penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Successful.name());
                    penaltyEodLogDataDto.setLogMessage(successMessageLog);
                    penaltyEodLogDataDto.setTotalSuccessful(1);
                    EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(penalRatePenalty).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).repaymentScheduleId(schedule.getId().toString()).build();
                    penaltyEodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                    if (penalRatePenalty.compareTo(BigDecimal.ZERO) > 0) {

                        return PenaltyAccrualResult.builder().eodPenaltyRecordModel(penaltyRecord).loanRepaymentScheduleModel(schedule).penaltyAccrualAmount(penalRatePenalty).eodLogDataDto(penaltyEodLogDataDto).build();

                    }
                }
            } else {
                String returnMessage = "No Penalty Accrual for loan ID [" + loan.getLoanId() + "] penal rate set to zero";

                EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                penaltyRecord.setLoanId(loan.getLoanId());
                penaltyRecord.setRepaymentScheduleId(schedule.getId());
                penaltyRecord.setPenalty(BigDecimal.ZERO);
                penaltyRecord.setStatus(EODStatusEnum.Failed);
                penaltyRecord.setDescription(returnMessage);

                eodPenaltyRecordRepository.save(penaltyRecord);

                penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                penaltyEodLogDataDto.setLogMessage(returnMessage);
                penaltyEodLogDataDto.setTotalFailed(1);

                logEODActivity(penaltyEodLogDataDto, executorIsLast);


                return null;
            }
        } catch (Exception ex) {
            String returnMessage = "No Penalty Accrual for loan ID [" + loan.getLoanId() + "], exception thrown" + CommonUtil.getStackTraceAsString(ex, 100);

            EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
            penaltyRecord.setLoanId(loan.getLoanId());
            penaltyRecord.setRepaymentScheduleId(schedule.getId());
            penaltyRecord.setPenalty(BigDecimal.ZERO);
            penaltyRecord.setStatus(EODStatusEnum.Failed);
            penaltyRecord.setDescription(returnMessage);

            eodPenaltyRecordRepository.save(penaltyRecord);

            penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
            penaltyEodLogDataDto.setLogMessage(returnMessage);
            penaltyEodLogDataDto.setTotalFailed(1);

            logEODActivity(penaltyEodLogDataDto, executorIsLast);

            return null;
        }

        return null;

    }


    private AccrualTransactionProcessingResult postInterestAccrualJournalPerProduct(BigDecimal interestAccrued, ProductModel productModel, LocalDate cobDate) throws Exception {

        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        log.info("EodActivitiesService | productResponseDto | {}", objectMapper.writeValueAsString(productModel));

        Optional<AccountingEntryModel> accountingEntry =  accountEntryRepository.findByProductIdAndAccountEvent(productModel.getId(), AccountingEntryEvent.INTEREST_ACCRUAL.getValue());

        if (!accountingEntry.isPresent()) {
            log.error("EodActivitiesService | No accounting entry found for interest accrual | Product ID: {}", productModel.getName());

            throw new LoanAccrualException(String.format("Interest Accrual failed - No accounting entries found for interest accrual: %s - Loan Ref: %s", productModel.getName()));

        }
        List<AccountingEntryLedgerModel> accountingEntryLedgerModelList =  accountEntryLedgerRepository.findAllByAccountingEntryId(accountingEntry.get().getId());

        accountingEntryLedgerModelList
                // Filter for empty ledgers
                .stream().filter(ledger -> StringUtils.isNotBlank(ledger.getAccountNumber())).forEach(ledger -> {
                    if (ledger.getType().equalsIgnoreCase("Debit")) {
                        TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder().debitAccountNumber(ledger.getAccountNumber()).debitNarration(String.format("Interest Accrual - Loan Product: %s", productModel.getName())).debitAmount(interestAccrued).build();

                        debitEntries.add(debitEntry);
                    } else {
                        TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder().creditAccountNumber(ledger.getAccountNumber()).creditNarration(String.format("Interest Accrual - Loan Product: %s", productModel.getName())).creditAmount(interestAccrued).build();

                        creditEntries.add(creditEntry);
                    }

                });

        // Validate correctness of ledger entries
        if (debitEntries.isEmpty()) { // The debit entries for the ledger have to be populated

            throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - accrual receivable ledger is missing", productModel.getName()));

        } else if (creditEntries.isEmpty()) { // The credit entries for the ledger have to be populated

            throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - accrual revenue ledger is missing", productModel.getName()));

        } else if (debitEntries.size() != creditEntries.size()) { // The number of debit and credit entries have
            // to be
            // the same
            throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - mismatch number of debit ledgers are not equal to number of credit ledgers", productModel.getName()));
        }

        TransactionJournalDto transactionJournalDto = null;
        JournalResponseStatus journalResponseStatus = null;

        try {
            transactionJournalDto = TransactionJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(SYSTEM_NAME)
                    .approvedBy(SYSTEM_NAME)
                    // .loanContractId(loan.getLoanId().toString())
                    .transactionCategory(TRANSACTION_CATEGORY_SYSTEM)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode("HQ").approvedByBranchCode("HQ").thirdPartySource(SYSTEM_NAME)
                    .currencyCode(productModel.getCurrency()).approvedDate(getUTCDateTimeStampAt2AM())
                    .initiatedDate(getUTCDateTimeStampAt2AM()).valueDate(String.valueOf(cobDate))
                    // .loanContractId(loan.getLoanAccount())
                    .isFuture(false).isCrossCurrency(false).channelId(CHANNEL_ID)
                    .creditEntries(creditEntries).debitEntries(debitEntries)
                    .reconciliationRemarks(String.format("Interest Accrual - Loan Product: %s", productModel.getName()))
                    .build();

            // Post Journal accrued to customer account
            journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
            log.info("EodActivitiesService | Interest accured journal posted | {}", journalResponseStatus.getJournal_response_body());

        } catch (Exception e) {
            log.error("EODInterestAccrualService | Error processing accrual | " + interestAccrued + " on " + " loan product: " + productModel.getName(), e);

            String eodMessage = String.format("Interest accrual  journal posting failed for loan product: %s, Error details: request: %s, response: %s, stack-trace: %s", productModel.getName(), transactionJournalDto != null ? objectMapper.writeValueAsString(transactionJournalDto) : "", journalResponseStatus != null ? objectMapper.writeValueAsString(journalResponseStatus) : "", CommonUtil.getStackTraceAsString(e, 4));

            throw new LoanAccrualException(eodMessage);
        }

        return new AccrualTransactionProcessingResult(transactionJournalDto, journalResponseStatus, debitEntries, creditEntries);

    }



    public void updateLoanScheduleStartDates(LoanModel loan, List<LoanRepaymentScheduleModel> loanRepaymentSchedules) {
        try {
            int index = 0;

            for (LoanRepaymentScheduleModel schedule : loanRepaymentSchedules) {
                if (index == 0) {
                    if (loan.getDisburseDate() != null) {
                        schedule.setScheduleStartDate(loan.getDisburseDate().toLocalDateTime().toLocalDate());
                    } else {
                        int daysCount = 0;
                        if (loan.getRepaymentFrequency().equals(LoanRepaymentFrequency.CUSTOM)) {
                            daysCount = loan.getCustomTenor() * CommonUtil.getCustomPeriodInDays(loan.getCustomTenorDuration());
                        } else {
                            daysCount = CommonUtil.getLoanTenorInDays(loan.getTenorPeriod());

                        }
                        schedule.setScheduleStartDate(schedule.getDueDate().minusDays(daysCount));
                    }
                    loanRepaymentScheduleRepository.save(schedule);
                } else {
                    schedule.setScheduleStartDate(loanRepaymentSchedules.get(index - 1).getDueDate());
                    loanRepaymentScheduleRepository.save(schedule);
                }
                index++;
            }
        } catch (Exception e) {
            log.error("Error updating loan schedule start date", e);
        }

    }

    @NotNull
    private static EODLogDataDto createEODLogDataFromTemplate(EODLogDataDto eodLogDataDtoTemplate) {
        EODLogDataDto eodLogDataDto = new EODLogDataDto();

        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);
        return eodLogDataDto;
    }

    public void logEODActivity(EODLogDataDto eodLogDataDto, boolean hasEocRunEnded) {

        try {
            EODLogDto eodLogDto = new EODLogDto();

            eodLogDataDto.setTimeStamp(LocalDateTime.now());

            eodLogDto.setLogData(List.of(eodLogDataDto));

            eodActivityLoggingClient.logEODActivity(eodLogDto);

            log.info("logging EOC accrual activity {}", eodLogDto.toString());

            // Run notification if Activity has ended
            if (hasEocRunEnded) {
                EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder().ActivityRunId(eodLogDataDto.getEocRunId()).Status(true).CurrentlyRunningEoCId(eodLogDataDto.getEocRunId()).CycleId(eodLogDataDto.getEocRunId()).BranchCode(eodLogDataDto.getBranchCode()).BranchName(eodLogDataDto.getBranchName()).build();
                eoDActivityEndNotificationClient.logEODEndActivityNotification(eodEndNotificationDto);

                // Send notification to Kafka
                UpdateActivityRunStatusRequestDto updateActivityRunStatusRequestDto = new UpdateActivityRunStatusRequestDto();
                updateActivityRunStatusRequestDto.setEocRunId(eodLogDataDto.getEocRunId());
                updateActivityRunStatusRequestDto.setActivityId(eodLogDataDto.getActivityId());
                updateActivityRunStatusRequestDto.setStatus(EODStatusEnum.Successful.name());
                updateActivityRunStatusRequestDto.setTotalVolumesToBeProcessed(loansForInterestAccrualCount);
                updateActivityRunStatusRequestDto.setTotalVolumesProcessed(totalInterestAccrualProcessedCount);
                updateActivityRunStatusRequestDto.setTotalVolumesFailed(totalInterestAccrualFailedCount);
                updateActivityRunStatusRequestDto.setTotalVolumesSkipped(totalInterestAccrualSkippedCount);
                updateActivityRunStatusRequestDto.setTotalVolumePassed(totalInterestAccrualSuccessCount);
                kafkaProducer.sendMessage(updateActivityRunStatusRequestDto.toString(), EOC_KAFKA_TOPIC);

            }
        } catch (Exception ex) {
            log.info("Error logging EOC accrual activity {}", ex.getMessage());
        }

    }

}
