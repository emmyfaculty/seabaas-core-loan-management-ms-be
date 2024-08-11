package com.bazaratech.seabaas.services;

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
import java.util.stream.Collectors;

import com.bazaratech.seabaas.enums.EODStatusEnum;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.eod.EODActivityLoggingClient;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.DebitEntries;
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
        private final TaxDetailRetriever taxDetailRetriever;
        private final ChargeDetailRetriever chargeDetailsRetriever;

        //private String EodStatus;
        //private String EodMessage;

        public EODLoanRepaymentService(EODRepaymentRecordRepository eodRecordRepository,
                        LoanRepository loanRepository, LoanDisbursementService loanDisbursementService,
                        RetrieveProductCreditFactoryDetails productDetails,
                        AccountRetrieverClient accountRetrieverClient,
                        AccountManagementClient accountManagementClient,
                        EODActivityLoggingClient eodActivityLoggingClient,
                        LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                        TaxDetailRetriever taxDetailRetriever, ChargeDetailRetriever chargeDetailsRetriever) {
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
        }

        public void processEODForDueRepayments(List<LoanRepaymentScheduleModel> dueLoanRepayments,
                                               EODRunTriggerDto eodRunTriggerDto) {
                try {

                        String token = getCurrentUserToken();

                        EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto,
                                dueLoanRepayments.size(), EOD_LOAN_REPAYMENTS);

                        log.info("EodActivitiesService | LOANS DUE FOR REPAYMENT | COUNT [{}]", dueLoanRepayments.size());

                        final int[] count = {0};

                        Map<UUID, List<LoanRepaymentScheduleModel>> dueLoanRepaymeentsByLoanId = dueLoanRepayments.stream()
                                .collect(Collectors.groupingBy(LoanRepaymentScheduleModel::getLoanId));

                        //Process by loan id to prevent concurrent modification on the same loan
                        dueLoanRepaymeentsByLoanId.entrySet().parallelStream().forEach(entry -> {

                                UUID loanId = entry.getKey();

                                List<LoanRepaymentScheduleModel> dueLoanRepaymentForLoanId = entry.getValue();

                                dueLoanRepaymentForLoanId.forEach(dueLoanRepayment -> {

                                        boolean executorIsLast = dueLoanRepayments.size() - (count[0] + 1) == 0;

                                        String eodStatus = null;
                                        String eodMessage = null;

                                        LoanModel loan = loanRepository.findByLoanId(loanId).get();

                                        try {
                                                ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                                                        .fetchAccountDetails(loan.getRepaymentAcct(),
                                                                CommonUtil.prependBearerToAccessToken(
                                                                        token));

                                                Pair<String, String> repaymentResult = processRepayment(dueLoanRepayment, token, accountDetails);

                                                eodStatus = repaymentResult.getLeft();
                                                eodMessage = repaymentResult.getRight();


                                                EODRepaymentRecordModel eodRepaymentRecord = new EODRepaymentRecordModel();
                                                eodRepaymentRecord.setLoanId(dueLoanRepayment.getLoanId());
                                                eodRepaymentRecord.setRepaymentDate(LocalDateTime.now());
                                                eodRepaymentRecord.setRepaymentScheduleId(dueLoanRepayment.getId());
                                                eodRepaymentRecord.setAmount(dueLoanRepayment.getTotalAmount());
                                                eodRepaymentRecord.setStatus(eodStatus);
                                                eodRepaymentRecord.setDescription(eodMessage);
                                                eodRecordRepository.save(eodRepaymentRecord);

                                                Optional<LoanModel> loanModel = loanRepository.findByLoanId(dueLoanRepayment.getId());
                                                EODRepaymentLogObjectDto eodLogObjectDto;

                                                EODLogDataDto eodLogDataDto = new EODLogDataDto();
                                                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                                if (loanModel.isPresent()) {
                                                        loan = loanModel.get();

                                                        eodLogObjectDto = EODRepaymentLogObjectDto.builder()
                                                                .loanId(loan.getLoanId() != null
                                                                        ? loan.getLoanId().toString()
                                                                        : "")
                                                                .loanAccountNumber(loan.getLoanAccount() != null
                                                                        ? loan.getLoanAccount()
                                                                        : "")
                                                                .repaymentAccountNumber(loan.getRepaymentAcct() != null
                                                                        ? loan.getRepaymentAcct().toString()
                                                                        : "")
                                                                .totalRepaymentAmount(dueLoanRepayment.getTotalAmount())
                                                                .principalRepaymentAmount(dueLoanRepayment.getPrincipal())
                                                                .interestRepaymentAmount(dueLoanRepayment.getInterest())
                                                                .penaltyRepaymentAmount(dueLoanRepayment.getPenalty())
                                                                .repaymentAccountBalance(accountDetails.getBody().getValue().getClearedBalance().toString())
                                                                .reasonForFailure(eodMessage)
                                                                .build();

                                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                                        loan.setLastEodDate(LocalDateTime.now());
                                                        loanRepository.save(loan);
                                                } else {

                                                        eodLogObjectDto = EODRepaymentLogObjectDto.builder()
                                                                .loanId(null)
                                                                .totalRepaymentAmount(dueLoanRepayment.getTotalAmount())
                                                                .principalRepaymentAmount(dueLoanRepayment.getPrincipal())
                                                                .interestRepaymentAmount(dueLoanRepayment.getInterest())
                                                                .penaltyRepaymentAmount(dueLoanRepayment.getPenalty())
                                                                .reasonForFailure("Loan not found")
                                                                .build();
                                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                                }

                                                eodLogDataDto.setActivityStatus("Successful");
                                                eodLogDataDto.setTotalSuccessful(1);
                                                eodLogDataDto.setLogMessage(String.format("Loan Repayment for %s: %s",
                                                        loan != null ? loan.getLoanAccount() : dueLoanRepayment.getLoanId(), eodMessage));
                                                eodLogDataDto.setHasActivityRunEnded(executorIsLast);
                                                eodLogDataDto.setActivityName(EOD_LOAN_REPAYMENTS);
                                                eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                                logEODActivity(eodLogDataDto);

                                        } catch (Exception e) {
                                                eodStatus = "Failed";

                                                eodMessage = CommonUtil.getStackTraceAsString(e, 4);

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
                                                eodRepaymentRecord.setStatus(eodStatus);
                                                eodRepaymentRecord.setDescription(eodMessage);
                                                eodRecordRepository.save(eodRepaymentRecord);

                                                Optional<LoanModel> loanModel = loanRepository.findByLoanId(dueLoanRepayment.getId());
                                                EODRepaymentLogObjectDto eodLogObjectDto = new EODRepaymentLogObjectDto();

                                                if (loanModel.isPresent()) {
                                                        loan = loanModel.get();

                                                        loan.setLastEodDate(LocalDateTime.now());
                                                        loanRepository.save(loan);

                                                        eodLogObjectDto = EODRepaymentLogObjectDto.builder()
                                                                .loanId(loan.getLoanAccount() != null
                                                                        ? loan.getLoanAccount()
                                                                        : "")
                                                                .totalRepaymentAmount(dueLoanRepayment.getTotalAmount())
                                                                .principalRepaymentAmount(dueLoanRepayment.getPrincipal())
                                                                .interestRepaymentAmount(dueLoanRepayment.getInterest())
                                                                .penaltyRepaymentAmount(dueLoanRepayment.getPenalty())
                                                                .reasonForFailure(eodMessage)
                                                                .build();
                                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                                } else {

                                                        eodLogObjectDto = EODRepaymentLogObjectDto.builder()
                                                                .loanId(null)
                                                                .totalRepaymentAmount(dueLoanRepayment.getTotalAmount())
                                                                .principalRepaymentAmount(dueLoanRepayment.getPrincipal())
                                                                .interestRepaymentAmount(dueLoanRepayment.getInterest())
                                                                .penaltyRepaymentAmount(dueLoanRepayment.getPenalty())
                                                                .reasonForFailure(eodMessage)
                                                                .build();
                                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                                }

                                                eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                                                eodLogDataDto.setTotalFailed(1);
                                                eodLogDataDto.setLogMessage(String.format("Error processing loan Repayment for %s: %s",
                                                        loan.getLoanAccount(), eodMessage));

                                                eodLogDataDto.setHasActivityRunEnded(executorIsLast);

                                                eodLogDataDto.setActivityName(EOD_LOAN_REPAYMENTS);
                                                eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                                logEODActivity(eodLogDataDto);

                                        } finally {
                                                count[0] += 1;
                                        }
                                });
                        });
                } catch (Exception ex) {
                        log.error("Error executing EODLoanRepaymentService | processEODForDueRepayments |", ex);
                }
        }

        private Pair<String, String> processRepayment(LoanRepaymentScheduleModel schedule, String accessToken, ResponseEntity<AccountRetrieverResponseDto> accountDetails) {

                String eodStatus = null;
                StringBuilder eodMessage = new StringBuilder();
          
                log.info("EodActivitiesService | Processing repayment for loan ID [{}]", schedule.getLoanId());

                LoanModel loan = loanRepository.findByLoanId(schedule.getLoanId()).get();

                BigDecimal customerAvailableBalance = BigDecimal.ZERO;

                if (schedule.getPaymentStatus() != LoanRepaymentStatus.PAID) {


                        if(accountDetails.getBody().getValue() == null ) {
                                throw new InternalErrorException(String.format("Repayment Account %s for Loan Account: %s not found", loan.getRepaymentAcct(), loan.getLoanAccount()));
                        }

                        AccountRetrieverResponseDto.AccountValue account = accountDetails.getBody().getValue();

                        customerAvailableBalance = account.getClearedBalance()
                                                .subtract(account.getMinBalance());

                        if (customerAvailableBalance == null || customerAvailableBalance.compareTo(BigDecimal.ZERO) <= 0.0) {

                                log.info("EodActivitiesService | skipped : {} | Insufficient balance in customer account",
                                                loan.getRepaymentAcct());

                                eodStatus = EODStatusEnum.Failed.name();
                                eodMessage.append(String.format("Insufficient balance in customer account %s | balance %.2f", loan.getRepaymentAcct(), account.getClearedBalance()));

                        } else {

                                customerAvailableBalance = account.getClearedBalance()
                                                        .subtract(account.getMinBalance());

                                BigDecimal totalOwed = schedule.getTotalAmount();
                                BigDecimal totalInterestOwed = schedule.getInterest();
                                BigDecimal totalPrincipalOwed = schedule.getPrincipal();

                                BigDecimal totalChargesOwed = BigDecimal.ZERO;
                                BigDecimal totalPenalty = BigDecimal.ZERO;
                                BigDecimal totalTaxesOwed = BigDecimal.ZERO;
                                BigDecimal totalTaxAppliedToChargesOnInterestRepayment = BigDecimal.ZERO;
                                BigDecimal totalTaxAppliedToChargesOnInterestPrincipal = BigDecimal.ZERO;
                                Map<String, BigDecimal> postedTaxChargeResultMap = new HashMap<>();

                                ProductResponseDto productResponseDto = productDetails
                                                .retrieveProductDetails(loan.getProductId());

                                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                                if (LoanRepaymentStatus.DUE == schedule.getPaymentStatus()) {
                                        // charges and taxes on interest repayments
                                        BigDecimal totalChargeAmountOnInterestRepayment = BigDecimal.ZERO;
                                        BigDecimal totalTaxAmountOnInterestRepayment = BigDecimal.ZERO;
                                        if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                totalChargeAmountOnInterestRepayment = loanDisbursementService
                                                                .getTotalChargesAmountPerAccountEvent(
                                                                                productResponseDto,
                                                                                INTEREST_REPAYMENT,
                                                                                roundBigDecimalAmount(
                                                                                                totalInterestOwed),
                                                                                accessToken);
                                                totalTaxAppliedToChargesOnInterestRepayment = loanDisbursementService
                                                                .getTotalTaxAppliedToChargesPerAccountEvent(
                                                                                productResponseDto,
                                                                                INTEREST_REPAYMENT,
                                                                                roundBigDecimalAmount(
                                                                                                totalInterestOwed),
                                                                                accessToken);
                                                totalTaxAmountOnInterestRepayment = loanDisbursementService
                                                                .getTotalTaxAmountPerAccountEvent(
                                                                                productResponseDto,
                                                                                INTEREST_REPAYMENT,
                                                                                roundBigDecimalAmount(
                                                                                                totalInterestOwed),
                                                                                accessToken);
                                        }
                                        // charges and taxes on principal repayments
                                        BigDecimal totalChargeAmountOnInterestPrincipal = BigDecimal.ZERO;
                                        BigDecimal totalTaxAmountOnInterestPrincipal = BigDecimal.ZERO;
                                        if (totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                totalChargeAmountOnInterestPrincipal = loanDisbursementService
                                                                .getTotalChargesAmountPerAccountEvent(
                                                                                productResponseDto,
                                                                                PRINCIPAL_REPAYMENT,
                                                                                roundBigDecimalAmount(
                                                                                                totalPrincipalOwed),
                                                                                accessToken);
                                                totalTaxAppliedToChargesOnInterestPrincipal = loanDisbursementService
                                                                .getTotalTaxAppliedToChargesPerAccountEvent(
                                                                                productResponseDto,
                                                                                PRINCIPAL_REPAYMENT,
                                                                                roundBigDecimalAmount(
                                                                                                totalPrincipalOwed),
                                                                                accessToken);
                                                totalTaxAmountOnInterestPrincipal = loanDisbursementService
                                                                .getTotalTaxAmountPerAccountEvent(
                                                                                productResponseDto,
                                                                                PRINCIPAL_REPAYMENT,
                                                                                roundBigDecimalAmount(
                                                                                                totalPrincipalOwed),
                                                                                accessToken);
                                        }

                                        totalTaxesOwed = totalTaxAppliedToChargesOnInterestRepayment
                                                        .add(totalTaxAmountOnInterestRepayment)
                                                        .add(totalTaxAppliedToChargesOnInterestPrincipal)
                                                        .add(totalTaxAmountOnInterestPrincipal);
                                        totalChargesOwed = totalChargeAmountOnInterestRepayment
                                                        .add(totalChargeAmountOnInterestPrincipal);

                                        schedule.setFees(totalChargesOwed);
                                        schedule.setTaxes(totalTaxesOwed);
                                        schedule = loanRepaymentScheduleRepository.save(schedule);
                                }

                                if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {
                                        totalOwed = schedule.getTotalAmount().subtract(schedule.getTotalAmountPaid());
                                        totalInterestOwed = schedule.getInterest().subtract(schedule.getInterestPaid());
                                        totalPrincipalOwed = schedule.getPrincipal()
                                                        .subtract(schedule.getPrincipalPaid());
                                        totalChargesOwed = schedule.getFees().subtract(schedule.getFeesPaid());
                                        totalTaxesOwed = schedule.getTaxes().subtract(schedule.getTaxesPaid());
                                }

                                if (schedule.getPaymentStatus() == LoanRepaymentStatus.LATE) {
                                        totalPenalty = schedule.getPenalty().subtract(schedule.getPenaltyPaid());
                                }

                                log.info("EodActivitiesService | Loan ID [{}] | Interest [{}] | Principal [{}]",
                                                loan.getLoanId(), totalInterestOwed,
                                                totalPrincipalOwed);

                                if (totalPenalty.compareTo(BigDecimal.ZERO) != 0) {
                                        totalOwed = totalOwed.add(totalPenalty);
                                }

                                BigDecimal totalOwedChargesAndTaxes = totalChargesOwed.add(totalTaxesOwed);

                                //If there are taxes and charges owed...
                                if (totalOwedChargesAndTaxes.compareTo(BigDecimal.ZERO) > 0
                                                && totalOwedChargesAndTaxes.compareTo(customerAvailableBalance) < 0) {
                                        customerAvailableBalance = customerAvailableBalance.subtract(totalOwedChargesAndTaxes);
                                        try {
                                                if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                        postInterestOrPrincipalRepaymentTaxToJournal(
                                                                        postedTaxChargeResultMap, loan,
                                                                        roundBigDecimalAmount(totalInterestOwed),
                                                                        INTEREST_REPAYMENT,
                                                                        schedule, productResponseDto,
                                                                        accessToken);
                                                        postInterestOrPrincipalChargesToJournal(
                                                                        postedTaxChargeResultMap, loan,
                                                                        productResponseDto,
                                                                        roundBigDecimalAmount(totalInterestOwed),
                                                                        INTEREST_REPAYMENT, schedule,
                                                                        accessToken);

                                                        CustomerJournalDto customerJournalDto = CustomerJournalDto
                                                                        .builder()
                                                                        .requestId(UUID.randomUUID()
                                                                                        .toString())
                                                                        .initiatedBy(loan
                                                                                        .getCreatedBy())
                                                                        .approvedBy(loan.getReviewedBy())
                                                                        .transactionCategory(
                                                                                        TRANSACTION_CATEGORY)
                                                                        .loanContractId(loan.getLoanId()
                                                                                        .toString())
                                                                        .transactionSource(
                                                                                        TRANSACTION_SOURCE)
                                                                        .transactionSubSource(
                                                                                        TRANSACTION_SUBSOURCE)
                                                                        .initiatedByBranchCode(loan
                                                                                        .getInitiatorBranch())
                                                                        .approvedByBranchCode(loan
                                                                                        .getReviewerBranch())
                                                                        .thirdPartySource(SYSTEM_NAME)
                                                                        .currencyCode(loan
                                                                                        .getCurrency())
                                                                        .approvedDate(getUTCDateTimeStamp())
                                                                        .initiatedDate(getUTCDateTimeStamp())
                                                                        .valueDate(getUTCDateTimeStamp())
                                                                        .loanContractId(loan
                                                                                        .getLoanAccount())
                                                                        .isFuture(false)
                                                                        .isCrossCurrency(true)
                                                                        .creditEntries(creditEntries)
                                                                        .debitEntries(debitEntries)
                                                                        .build();
                                                        loanDisbursementService
                                                                        .postJournalEntry(
                                                                                        customerJournalDto);

                                                }

                                                if (totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                        postInterestOrPrincipalRepaymentTaxToJournal(
                                                                        postedTaxChargeResultMap, loan,
                                                                        roundBigDecimalAmount(totalPrincipalOwed),
                                                                        PRINCIPAL_REPAYMENT,
                                                                        schedule, productResponseDto,
                                                                        accessToken);
                                                        postInterestOrPrincipalChargesToJournal(
                                                                        postedTaxChargeResultMap, loan,
                                                                        productResponseDto,
                                                                        roundBigDecimalAmount(totalPrincipalOwed),
                                                                        PRINCIPAL_REPAYMENT, schedule,
                                                                        accessToken);

                                                        CustomerJournalDto customerJournalDto = CustomerJournalDto
                                                                        .builder()
                                                                        .requestId(UUID.randomUUID()
                                                                                        .toString())
                                                                        .initiatedBy(loan
                                                                                        .getCreatedBy())
                                                                        .approvedBy(loan.getReviewedBy())
                                                                        .transactionCategory(
                                                                                        TRANSACTION_CATEGORY)
                                                                        .loanContractId(loan.getLoanId()
                                                                                        .toString())
                                                                        .transactionSource(
                                                                                        TRANSACTION_SOURCE)
                                                                        .transactionSubSource(
                                                                                        TRANSACTION_SUBSOURCE)
                                                                        .initiatedByBranchCode(loan
                                                                                        .getInitiatorBranch())
                                                                        .approvedByBranchCode(loan
                                                                                        .getReviewerBranch())
                                                                        .thirdPartySource(SYSTEM_NAME)
                                                                        .currencyCode(loan
                                                                                        .getCurrency())
                                                                        .approvedDate(getUTCDateTimeStamp())
                                                                        .initiatedDate(getUTCDateTimeStamp())
                                                                        .valueDate(getUTCDateTimeStamp())
                                                                        .loanContractId(loan
                                                                                        .getLoanAccount())
                                                                        .isFuture(false)
                                                                        .isCrossCurrency(true)
                                                                        .creditEntries(creditEntries)
                                                                        .debitEntries(debitEntries)
                                                                        .build();
                                                        loanDisbursementService
                                                                        .postJournalEntry(
                                                                                        customerJournalDto);
                                                }

                                                if (postedTaxChargeResultMap.get(POSTED_TAX_AMOUNT)
                                                                .compareTo(BigDecimal.ZERO) > 0) {
                                                        schedule.setTaxesPaid(postedTaxChargeResultMap
                                                                        .get(POSTED_TAX_AMOUNT));

                                                }

                                                if (postedTaxChargeResultMap.get(POSTED_CHARGE_AMOUNT)
                                                                .compareTo(BigDecimal.ZERO) > 0) {
                                                        schedule.setFeesPaid(postedTaxChargeResultMap
                                                                        .get(POSTED_CHARGE_AMOUNT));

                                                }

                                                eodStatus = EODStatusEnum.Successful.name();
                                                eodMessage.append(String.format("\nEodActivitiesService | paying taxes and charges for loan ID [ %s] | charge amount %.2f | tax amount %.2f", loan.getLoanAccount(),
                                                        postedTaxChargeResultMap.get(POSTED_CHARGE_AMOUNT),postedTaxChargeResultMap.get(POSTED_TAX_AMOUNT)));

                                        } catch (Exception e) {
                                                log.error("EodActivitiesService | Error paying taxes and charges for loan ID ["
                                                                + loan.getLoanId() + "]", e);

                                                eodStatus = EODStatusEnum.Failed.name();
                                                eodMessage.append(String.format("\nEodActivitiesService | Error paying taxes and charges for loan ID [ %s] | %s", loan.getLoanAccount(),e.getMessage()));

                                                //throw e;
                                        }
                                }

                                //If total owed is less than customer's available balance
                                if (totalOwed.compareTo(customerAvailableBalance) < 0) {

                                        try {
                                                if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
                                                        Pair<String, String> result = postPenaltyPaymentJournal(loan, totalPenalty);

                                                        eodStatus = result.getLeft();
                                                        eodMessage.append(result.getRight());

                                                }


                                                Pair<String, String> result = postInterestPaymentJournal(loan,
                                                                roundBigDecimalAmount(totalInterestOwed));

                                                eodMessage.append(result.getRight());

                                                result = postPrincipalPaymentJournal(loan,
                                                                roundBigDecimalAmount(totalPrincipalOwed));

                                                eodStatus = result.getLeft();
                                                eodMessage.append(result.getRight());

                                                schedule.setTotalAmountPaid(schedule.getTotalAmount());
                                                schedule.setInterestPaid(schedule.getInterest());
                                                schedule.setPrincipalPaid(schedule.getPrincipal());
                                                schedule.setPaymentStatus(LoanRepaymentStatus.PAID);

                                                loanRepaymentScheduleRepository.save(schedule);

                                        } catch (Exception e) {
                                                log.error("EodActivitiesService | Error paying interest for loan ID ["
                                                                + loan.getLoanAccount() + "]", e);

                                                eodStatus = EODStatusEnum.Failed.name();
                                                eodMessage.append(String.format("\nEodActivitiesService | Error paying interest for loan ID [ %s ]", loan.getLoanAccount()));

                                                throw new UnProcessableEntityException(eodMessage.toString());
                                        }
                                } else {

                                        log.error("EodActivitiesService | Attempting partial payment Total owed ["
                                                        + totalOwed + "] Payable amount + ["
                                                        + customerAvailableBalance
                                                        + "] for loan ID ["
                                                        + loan.getLoanId() + "]");

                                        if (customerAvailableBalance.compareTo(totalInterestOwed) > 0) {
                                                customerAvailableBalance = customerAvailableBalance.subtract(totalInterestOwed);

                                                try {
                                                        Pair<String, String> result = postInterestPaymentJournal(loan,
                                                                        roundBigDecimalAmount(totalInterestOwed));

                                                        eodMessage.append(result.getRight());

                                                        postPrincipalPaymentJournal(loan, customerAvailableBalance);

                                                        eodStatus = result.getLeft();
                                                        eodMessage.append(result.getRight());

                                                        schedule.setTotalAmountPaid(customerAvailableBalance);
                                                        schedule.setInterestPaid(totalInterestOwed);
                                                        schedule.setPrincipalPaid(customerAvailableBalance);
                                                        schedule.setPaymentStatus(
                                                                        LoanRepaymentStatus.PARTIALLY_PAID);
                                                        loanRepaymentScheduleRepository.save(schedule);

                                                } catch (Exception e) {
                                                        log.error(
                                                                        "EodActivitiesService | Error paying partial interest and principal for loan ID ["
                                                                                        + loan.getLoanAccount()
                                                                                        + "]",
                                                                        e);

                                                        eodStatus = EODStatusEnum.Failed.name();
                                                        eodMessage.append(String.format("\nEodActivitiesService | Error paying partial interest for loan ID [%s]: %s", loan.getLoanAccount(),
                                                                CommonUtil.getStackTraceAsString(e, 4)));

                                                        throw new UnProcessableEntityException(eodMessage.toString());
                                                }

                                        } else {
                                                try {
                                                        Pair<String, String> result = postInterestPaymentJournal(loan, customerAvailableBalance);

                                                        eodStatus = result.getLeft();
                                                        eodMessage.append(result.getRight());

                                                        schedule.setTotalAmountPaid(customerAvailableBalance);
                                                        schedule.setInterestPaid(customerAvailableBalance);
                                                        schedule.setPrincipalPaid(BigDecimal.ZERO);
                                                        schedule.setPaymentStatus(
                                                                        LoanRepaymentStatus.PARTIALLY_PAID);
                                                        loanRepaymentScheduleRepository.save(schedule);

                                                } catch (Exception e) {
                                                        log.error(
                                                                        "EodActivitiesService | Error paying partial interest and principal for loan ID ["
                                                                                        + loan.getLoanId()
                                                                                        + "]",
                                                                        e);

                                                        eodStatus = EODStatusEnum.Failed.name();
                                                        eodMessage.append(String.format("EodActivitiesService | Error paying partial interest for loan ID [%s] : %s", loan.getLoanAccount(), CommonUtil.getStackTraceAsString(e, 4)));

                                                        throw new UnProcessableEntityException(eodMessage.toString());
                                                }
                                        }

                                }

                        }
                }

                //eodStatus = "Success";
                //eodMessage = "Loan repayment success for [" + loan.getLoanId() + "]";

                return new ImmutablePair<>(eodStatus, eodMessage.toString());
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

                        log.info("logging EOC repayment activity {}", eodLogDto.toString());

                } catch (Exception ex) {
                        log.info("Error logging EOC repayment activity {}", ex.getMessage());
                }

        }

        private Pair<String, String> postPenaltyPaymentJournal(LoanModel loan, BigDecimal penalty) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                String eodStatus = null;
                String eodMessage = null;

                try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(loan.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.PenaltyRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Credit")) {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Penalty Repayment - Loan "  + loan.getProductName() +" - Loan Ref " +loan.getLoanAccount())
                                                        .creditAmount(penalty)
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration("Penalty Repayment - Loan "  + loan.getProductName() +" - Loan Ref " +loan.getLoanAccount())
                                        .debitAmount(penalty)
                                        .build();

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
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
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("EodActivitiesService | Penalty accrual journal posted | ", response);

                        eodStatus = EODStatusEnum.Successful.name();
                        eodMessage = "Penalty repayment success for [" + loan.getLoanAccount() + "]";

                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " ", e);

                        //eodStatus = EoDStatusEnum.Failed.name();
                        //eodMessage = "Penalty repayment failed for [" + loan.getLoanAccount() + "] FAILED | "
                        //                + e.getMessage();

                        throw e;
                }

                return new ImmutablePair<>(eodStatus, eodMessage);
        }

        private Pair<String, String> postPrincipalPaymentJournal(LoanModel loan, BigDecimal amountPaid) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                String eodStatus = null;
                String eodMessage = null;

                try {

                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(loan.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.PrincipalRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Credit")) {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Principal Payment - Loan "  + loan.getProductName() +" - Loan Ref " +loan.getLoanAccount())
                                                        .creditAmount(amountPaid)
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }

                        });

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration("Principal Payment - Loan "  + loan.getProductName() +" - Loan Ref " +loan.getLoanAccount())
                                        .debitAmount(amountPaid)
                                        .build();

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(loan.getCreatedBy())
                                        .approvedBy(loan.getReviewedBy())
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .loanContractId(loan.getLoanId().toString())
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
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        JournalResponseStatus journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);

                        eodStatus = EODStatusEnum.Successful.name();
                        eodMessage = "\nPrincipal repayment success for [" + loan.getLoanAccount() + "]";

                        log.info("EodActivitiesService | Interest principal payment journal posted | ",
                                        journalResponseStatus.getJournal_response_body());
                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing principal payment | " + amountPaid + " ", e);

                        eodStatus = EODStatusEnum.Failed.name();
                        eodMessage = "Interest repayment failed for [" + loan.getLoanAccount() + "] " + CommonUtil.getStackTraceAsString(e, 4);

                        throw new UnProcessableEntityException(eodMessage);
                }

                return new ImmutablePair<>(eodStatus, eodMessage);
        }

        private Pair<String, String> postInterestPaymentJournal(LoanModel loan, BigDecimal amountPaid) {

                log.info("EodActivitiesService | Processing interest payment for Approver branch [{}]",
                                loan.getReviewerBranch());

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                String eodStatus = null;
                String eodMessage = null;

                try {
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(loan.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.InterestRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Credit")) {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Interest Payment - Loan "  + loan.getProductName() +" - Loan Ref " +loan.getLoanAccount())
                                                        .creditAmount(amountPaid)
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }

                        });

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration("Interest Payment - Loan "  + loan.getProductName() +" - Loan Ref " +loan.getLoanAccount())
                                        .debitAmount(amountPaid)
                                        .build();

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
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
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        JournalResponseStatus journalResponseStatus = loanDisbursementService
                                        .postJournalEntry(customerJournalDto);

                        eodStatus = EODStatusEnum.Successful.name();
                        eodMessage = "\nInterest repayment success for [" + loan.getLoanAccount() + "]";
    
                        log.info("EodActivitiesService | Interest payment journal posted | {}",
                                        journalResponseStatus.getJournal_response_body());
                } catch (Exception e) {
                        eodStatus = EODStatusEnum.Failed.name();
                        eodMessage = "Interest repayment failed for [" + loan.getLoanAccount() + "] " + CommonUtil.getStackTraceAsString(e, 4);

                        log.error("EodActivitiesService | Error processing interest payment | " + amountPaid + " ", e);
                        throw  new UnProcessableEntityException(eodMessage);
                }

                return new ImmutablePair<>(eodStatus, eodMessage);
        }

        public Map<String, BigDecimal> postInterestOrPrincipalChargesToJournal(
                        Map<String, BigDecimal> postedTaxChargeResultMap,
                        final LoanModel loan, final ProductResponseDto productResponseDto, BigDecimal amount,
                        String eventName, final LoanRepaymentScheduleModel scheduleModel, final String accessToken) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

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
                                                                        chargeResponseBodyDto.getData().getCharge_impacted_ledgers());
                                                        if (revenueLedger != null && revenueLedger.getLedger_code() != null && totalPayableCharge.compareTo(BigDecimal.ZERO) > 0) {
                                                                String revenueLedgerCode = revenueLedger.getLedger_code();
                                                                String currency = chargeResponseBodyDto.getData()
                                                                                .getCurrency();
                                                                String feeNarration = "- Management Fee - ";
                                                                if (eventName.equals(AccountEventEnum.PenaltyRepayment.name()) ||
                                                                        eventName.equals(AccountEventEnum.PenaltyAccrual.name())) {
                                                                        feeNarration = "- Penalty Fee - ";
                                                                }

                                                                CustomerJournalDto.CreditEntries chargeCreditEntry = CustomerJournalDto.CreditEntries
                                                                                .builder()
                                                                                .creditAmount(totalPayableCharge)
                                                                                .creditNarration(eventName +" - " + feeNarration + charge.getChargeName() + " - Loan Ref " + loan.getLoanAccount())
                                                                                .creditAccountNumber(revenueLedgerCode)
                                                                                .build();

                                                                // create debit entry - that will later be posted to the
                                                                // journal
                                                                CustomerJournalDto.DebitEntries chargeDebitEntry = CustomerJournalDto.DebitEntries
                                                                                .builder()
                                                                                .debitAmount(totalPayableCharge)
                                                                                .debitNarration(eventName + feeNarration + charge.getChargeName() + " - Loan Ref " + loan.getLoanAccount())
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
                                                                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries
                                                                                                                .builder()
                                                                                                                .creditAmount(totalPayableTax)
                                                                                                                .creditNarration(eventName +" - " +applicableTax.getTax_name() + " applicable to " + charge.getChargeName() + " - Loan Ref " + loan.getLoanAccount())
                                                                                                                .creditAccountNumber(
                                                                                                                                taxResponseBodyDto
                                                                                                                                                .getData()
                                                                                                                                                .getTax_impacted_ledgers()
                                                                                                                                                .get(0)
                                                                                                                                                .getLedger_code())
                                                                                                                .build();

                                                                                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries
                                                                                                                .builder()
                                                                                                                .debitAmount(totalPayableTax)
                                                                                                                .debitNarration(eventName +" - " +applicableTax.getTax_name() + " applicable to " + charge.getChargeName() + " - Loan Ref " + loan.getLoanAccount())
                                                                                                                .debitAccountNumber(loan.getDisburseAcct())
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
                                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries
                                                                                .builder()
                                                                                .creditAmount(taxAmt)
                                                                                .creditNarration(eventName +" - " +tax.getChargeName() + " - Loan "+ loan.getProductName() +" - Loan Ref " + loan.getLoanAccount())
                                                                                .creditAccountNumber(taxResponseBodyDto
                                                                                                .getData()
                                                                                                .getTax_impacted_ledgers()
                                                                                                .get(0)
                                                                                                .getLedger_code())
                                                                                .build();

                                                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries
                                                                                .builder()
                                                                                .debitAmount(taxAmt)
                                                                                .debitNarration(eventName +" - " +tax.getChargeName() + " - Loan " + loan.getProductName() + " - Loan Ref " + loan.getLoanAccount())
                                                                                .debitAccountNumber(
                                                                                                loan.getDisburseAcct())
                                                                                .build();

                                                                CustomerJournalDto customerJournalDto = CustomerJournalDto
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
                                                                                .isCrossCurrency(true)
                                                                                .creditEntries(List.of(taxCreditEntry))
                                                                                .debitEntries(List.of(taxDebitEntry))
                                                                                .build();
                                                                loanDisbursementService
                                                                                .postJournalEntry(customerJournalDto);
                                                        }
                                                });
                        }
                }
                return postedTaxChargeResultMap;
        }

}
