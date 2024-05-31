package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.journal.CustomerJournalCreatorClient;
import com.bazaratech.seabaas.client.journal.JournalTransactionReversalClient;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ChargesTaxesPenaltyDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.JournalTransactionReversalDto;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;


@Service
@Slf4j
public class LoanDisbursementService {

    private final LoanRepository loanRepository;
    private final LoanDisbursementDetailsRepository loanDisbursementDetailsRepository;
    private final LoanDisbursementsRepository loanDisbursementsRepository;
    private final RetrieveProductDetails productDetails;
    private final CustomerJournalCreatorClient customerJournalCreatorClient;
    private final JournalTransactionReversalClient journalTransactionReversalClient;
    private final ObjectMapper objectMapper;
    private final ChargeDetailRetriever chargeDetailsRetriever;
    private final TaxDetailRetriever taxDetailRetriever;
    private final ChargesAndTaxesRepository chargesAndTaxesRepository;
    private final EquityContributionRepository equityContributionRepository;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    // Note::  Key => holds the 'id' of the charge/tax in charge_tax_table, and
    // Value => hold the transactionId returned upon successful journal posting
    Map<UUID, String> journalTransactionsMap = new ConcurrentHashMap<>();
    private AccountRetrieverClient accountRetrieverClient;
    private LoanModel loanModel;

    @Autowired
    public LoanDisbursementService(final LoanRepository loanRepository, final RetrieveProductDetails productDetails, final ChargeDetailRetriever chargeDetailsRetriever,
                                   final CustomerJournalCreatorClient customerJournalCreatorClient, final ObjectMapper objectMapper,
                                   final TaxDetailRetriever taxDetailRetriever, final ChargesAndTaxesRepository chargesAndTaxesRepository, final AccountRetrieverClient accountRetrieverClient,
                                   final JournalTransactionReversalClient journalTransactionReversalClient, final EquityContributionRepository equityContributionRepository,
                                   final LoanDisbursementDetailsRepository loanDisbursementDetailsRepository, final RetrieveUserDetailsService retrieveUserDetailsService, final LoanDisbursementsRepository loanDisbursementsRepository) {
        this.loanRepository = loanRepository;
        this.productDetails = productDetails;
        this.objectMapper = objectMapper;
        this.chargeDetailsRetriever = chargeDetailsRetriever;
        this.taxDetailRetriever = taxDetailRetriever;
        this.customerJournalCreatorClient = customerJournalCreatorClient;
        this.chargesAndTaxesRepository = chargesAndTaxesRepository;
        this.journalTransactionReversalClient = journalTransactionReversalClient;
        this.loanDisbursementDetailsRepository = loanDisbursementDetailsRepository;
        this.accountRetrieverClient = accountRetrieverClient;
        this.equityContributionRepository = equityContributionRepository;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.loanDisbursementsRepository = loanDisbursementsRepository;
    }


    public void disburseLoanInTranchesToCustomer(LoanModel loan, String accessToken) {

        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, accessToken);

        AccountEventEnum eventName = AccountEventEnum.Disbursement;
        log.info("CorporateLoanDisbursementService | disburseLoanInTranchesToCustomer |  initiating tranches loan disbursement for loan id [{}] ", loan.getLoanId());
        try {

            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.Disbursement);

            // ensures that transfer of equity contribution happens only during the 1st tranch disbursement otherwise it's skipped
            if (loan.getStatus().equals(LoanStatus.APPROVED)) {
                transferEquityContributionAmount(loan, accessToken);
            }

            Collection<LoanDisbursementModel> updatedLoanDisbursementModels = new HashSet<>();
            loan.getDisbursementTranches().stream()
                    .filter(disbursement -> (loan.getStatus().equals(LoanStatus.APPROVED) || loan.getStatus().equals(LoanStatus.DISBURSED)) && disbursement.getDisbursementStatus().equals(DisbursementStatusEnum.PENDING))
                    .filter(disbursement -> (loan.getDisburseMethod().equals(DisbursementMethodEnum.ON_APPROVAL) && disbursement.getTranchId() == 1) ||
                            (LocalDate.now().isBefore(disbursement.getScheduledDisbursementDate().toLocalDate()) || disbursement.getScheduledDisbursementDate().toLocalDate().isEqual(LocalDate.now())))
                    .forEach(disbursement -> {
                        CustomerJournalDto customerJournalRequestDto = createCustomerLoanTrancheDisbursementJournalDtoObject(loan, disbursement.getAmount().doubleValue(), accountingEntry.getDebitLedger().getAccountNumber());
                        String customerJournalRequestString = getCustomerJournalString(customerJournalRequestDto);
                        disbursement.setJournal_request_body(customerJournalRequestString);
                        disbursement.setLastModifiedById(userProfile.getId());
                        disbursement.setLastModifiedBy(userProfile.getUsername());
                        disbursement.setLastModifiedDate(LocalDateTime.now());

                        LoanDisbursementModel disbursementModel = loanDisbursementsRepository.save(disbursement);

                        // post journal for tranches disbursement to peerless
                        JournalResponseStatus journalStatusResponse = postJournalEntry(customerJournalRequestDto);
                        boolean isPosted = journalStatusResponse.is_posting_success();
                        disbursementModel.setDisbursed(isPosted);
                        disbursementModel.setJournal_response_body(journalStatusResponse.getJournal_response_body());
                        disbursementModel.setLastModifiedDate(LocalDateTime.now());
                        disbursementModel.setDisbursedDate(LocalDateTime.now());
                        disbursementModel.setDisbursementStatus(isPosted ? DisbursementStatusEnum.DISBURSED : DisbursementStatusEnum.PENDING);

                        if (isPosted) {
                            updatedLoanDisbursementModels.add(disbursementModel);
                            addJournalTransactionIdAndRecordIdToMap(journalStatusResponse.getTransactionId(), disbursementModel.getDisbursementId());
                            // calculate and apply upfront charge deductions on loan
                            applyUpfrontChargeDeductionsOnLoanDisbursed(loan, disbursement, productResponseDto, eventName, accessToken);
                            // calculate and apply upfront tax deductions on loan
                            applyUpfrontTaxDeductionsOnLoanDisbursed(loan, disbursement, productResponseDto, eventName, accessToken);
                        }

                    });
            loanDisbursementsRepository.saveAll(updatedLoanDisbursementModels);

            //TODO: This code block would never be null
            if (updatedLoanDisbursementModels != null) {
                LoanModel updatedLoan = loanRepository.findByLoanId(loan.getLoanId()).get();
                updatedLoan.setIsLoanRequest(false);
                updatedLoan.setIsLoanRecord(true);
                updatedLoan.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
                updatedLoan.setLastModifiedById(userProfile.getId());
                updatedLoan.setLastModifiedBy(userProfile.getUsername());
                if (updatedLoan.getDisburseDate() == null)
                    updatedLoan.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
                if (!updatedLoan.getStatus().equals(LoanStatus.DISBURSED))
                    updatedLoan.setStatus(LoanStatus.DISBURSED);
                if (!updatedLoan.getApplicationStage().equals(LoanActivityState.PERFORMING))
                    updatedLoan.setApplicationStage(LoanActivityState.PERFORMING);
                loanRepository.save(updatedLoan);
            }
        } catch (Exception exception) {
            log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | loan disbursement error: ", exception);
            initiateJournalTransactionsReversal();
            throw new InternalErrorException(exception.getMessage());
        }
    }

    private void transferEquityContributionAmount(LoanModel loan, String accessToken) {
        log.info("CorporateLoanDisbursementService | transferEquityContributionAmount |  initiating equity contribution deductions for loan id [{}] ", loan.getLoanId());
        JournalResponseStatus journalResponse;
        Optional<EquityContributionModel> equity = equityContributionRepository.findEquityByLoanId(loan);
        if ((loan.getEquityContribution() != null && loan.getEquityContribution().intValue() > 0) && (equity.isEmpty() || !equity.get().isTransactionSuccess()) &&
                isDisbursementToOtherCustomerAccount(loan)) {
            try {
                ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient.fetchAccountDetails(loan.getRepaymentAcct(), CommonUtil.prependBearerToAccessToken(accessToken));
                Double equityAmount = (loan.getPrincipal().doubleValue() * (loan.getEquityContribution().doubleValue() / 100));

                if (accountdetails.getBody() == null || accountdetails.getBody().getValue() == null ||
                        accountdetails.getBody().getValue().getClearedBalance() == null) {
                    throw new UnProcessableEntityException("Exception occurred while processing the account balance. Account response is missing account balance attribute");
                }
                if (accountdetails.getBody().getValue().getClearedBalance() < equityAmount) {
                    String msg = String.format("Insufficient balance. Equity contribution amount of %s. %s must be available in the repayment account: %s to complete this transaction", loan.getCurrency(), equityAmount, loan.getRepaymentAcct());
                    log.info(msg);
                    throw new NotFoundException(msg);
                } else {

                    CustomerJournalDto.CreditEntries creditEntry = CustomerJournalDto.CreditEntries.builder()
                            .creditAmount(equityAmount)
                            .creditNarration("Received as equity contribution for loan applied by customer : " + loan.getCustomerName() + " of account number: " + loan.getRepaymentAcct())
                            .creditAccountNumber(loan.getOtherAcctNo())
                            .build();

                    // create debit entry - with amount to be deducted from customer's repayment account.
                    CustomerJournalDto.DebitEntries debitEntry = CustomerJournalDto.DebitEntries.builder()
                            .debitAmount(equityAmount)
                            .debitNarration("Equity contribution amount for loan product: " + loan.getProductName())
                            .debitAccountNumber(loan.getRepaymentAcct())
                            .build();

                    CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                            .requestId(UUID.randomUUID().toString())
                            .initiatedBy(loan.getCreatedBy())
                            .approvedBy(loan.getReviewedBy())
                            .transactionCategory(TRANSACTION_CATEGORY)
                            .transactionSource(TRANSACTION_SOURCE)
                            .transactionSubSource(TRANSACTION_SUBSOURCE)
                            .initiatedByBranchCode(loan.getInitiatorBranch())
                            .approvedByBranchCode(loan.getReviewerBranch()) // need to change this
                            .thirdPartySource(SYSTEM_NAME)
                            .initiatedDate(getUTCDateTimeStamp())
                            .currencyCode(loan.getCurrency())
                            .approvedDate(getUTCDateTimeStamp())
                            .valueDate(getUTCDateTimeStamp())
                            .creditEntries(List.of(creditEntry))
                            .debitEntries(List.of(debitEntry))
                            .build();

                    journalResponse = postJournalEntry(customerJournalDto);
                    // logs the transaction in equity_contribution table
                    EquityContributionModel equityContributionModel = new EquityContributionModel();
                    //equityContributionModel.setLoanId(loan);//ToDo: Harrison to confirm relationship
                    equityContributionModel.setJournal_request_body(getCustomerJournalString(customerJournalDto));
                    equityContributionModel.setJournal_response_body(journalResponse.getJournal_response_body());
                    equityContributionModel.setDateCreated(LocalDateTime.now());
                    equityContributionModel.setCreatedBy(SYSTEM_NAME);
                    equityContributionModel.setCreatedById(loan.getReviewedById());
                    equityContributionModel.setTransactionSuccess(journalResponse.is_posting_success());
                    equityContributionModel.setTransactionReversed(false);
                    EquityContributionModel updatedModel = equityContributionRepository.save(equityContributionModel);
                    journalTransactionsMap.put(updatedModel.getId(), journalResponse.getTransactionId());
                    log.info("CorporateLoanDisbursementService | transferEquityContributionAmount |  Equity contribution of amount:{} deducted successfully from customer's repayment account ", equityAmount);
                }
            } catch (Exception exception) {
                log.error("Exception occurred: Exception details " + exception.getLocalizedMessage());
                throw new InternalErrorException(exception.getLocalizedMessage());
            }
        }
    }

    private boolean isDisbursementToOtherCustomerAccount(LoanModel loan) {
        return (loan.getOtherAcctNo() != null && (loan.getDisburseAcct() != loan.getOtherAcctNo() || loan.getRepaymentAcct() != loan.getOtherAcctNo()) &&
                loan.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.ACCOUNT_INFORMATION_OF_ANY_OTHER_CUSTOMER));
    }

    /**
     * Calculates Internal Bank charges(or any other charges) and taxes associated with these charges for any accountEvent passed (event type {@link AccountEventEnum})
     *  and post journals to peerless
     * @param loan
     * @param productResponseDto
     * @param eventName - {@link AccountEventEnum}
     * @param accessToken
     */
    @Transactional
    public void applyUpfrontChargeDeductionsOnLoanDisbursed(final LoanModel loan, final LoanDisbursementModel loanDisbursement, final ProductResponseDto productResponseDto,
                                                            AccountEventEnum eventName, final String accessToken) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((charge) -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            double totalPayableCharge = calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), CommonUtil.getNetPrincipleAfterEquityDeduction(loan));

                            // If charge is > 0 then create a journal for the charge
                            if (totalPayableCharge > 0) {
                                String currency = chargeResponseBodyDto.getData().getCurrency();
                                CustomerJournalDto.CreditEntries chargeCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                        .creditAmount(totalPayableCharge)
                                        .creditNarration("Upfront charges for :" + charge.getChargeName()
                                                + " on loan disbursement of " + currency + ". " + loanDisbursement.getAmount())
                                        .creditAccountNumber(chargeResponseBodyDto.getData().getCharge_impacted_ledgers().get(0).getLedger_code())
                                        .build();

                                // create debit entry - that will later be posted to the journal
                                CustomerJournalDto.DebitEntries chargeDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                        .debitAmount(totalPayableCharge)
                                        .debitNarration("Upfront charge deduction for :" + charge.getChargeName()
                                                + " on loan disbursed of " + currency + ". " + loanDisbursement.getAmount())
                                        .debitAccountNumber(loan.getDisburseAcct())
                                        .build();

                                // create a chargeAndTax object representing the transaction that will later be logged into the database
                                CustomerJournalDto customerJournalDto = createCustomerJournal(loan, currency, chargeCreditEntry, chargeDebitEntry);
                                ChargeAndTaxModel chargeAndTaxModel = createChargeObjectAppendToCollections(loan, loanDisbursement, customerJournalDto, charge, chargeResponseBodyDto, totalPayableCharge);
                                postJournalAndUpdateChargeTaxRecordInDB(loan, customerJournalDto, chargeAndTaxModel);

                                // if this charge is subject to tax, then calculate the tax amount and create a journal for each of the applicable tax.
                                chargeResponseBodyDto.getData().getCharge_applicable_taxes().stream()
                                        .forEach((applicableTax) -> {

                                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTax_id(), CommonUtil.prependBearerToAccessToken(accessToken));
                                            double totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), totalPayableCharge);

                                            if (totalPayableTax > 0) {
                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                                        .creditAmount(totalPayableTax)
                                                        .creditNarration("Tax Payable for the charge:" + charge.getChargeName()
                                                                + " of total amount of " + taxResponseBodyDto.getData().getCurrency() + ". " + totalPayableCharge +
                                                                " on loan disbursement of " + taxResponseBodyDto.getData().getCurrency() + ". " + loanDisbursement.getAmount())
                                                        .creditAccountNumber(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code())
                                                        .build();

                                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                                        .debitAmount(totalPayableTax)
                                                        .debitNarration("Upfront tax for Charge :" + charge.getChargeName()
                                                                + " of total amount of " + taxResponseBodyDto.getData().getCurrency() + ". " + totalPayableCharge)
                                                        .debitAccountNumber(loan.getDisburseAcct())
                                                        .build();

                                                // create a tax object representing the transaction that will later be logged into the database
                                                CustomerJournalDto customerJournal = createCustomerJournal(loan, taxResponseBodyDto.getData().getCurrency(), taxCreditEntry, taxDebitEntry);
                                                ChargeAndTaxModel taxModel = createChargeObjectAppendToCollections(loan, loanDisbursement, customerJournal, charge, taxResponseBodyDto, totalPayableTax);

                                                postJournalAndUpdateChargeTaxRecordInDB(loan, customerJournal, taxModel);

                                            }
                                        });
                            }
                        });
            }
        }
    }

    private JournalResponseStatus postJournalAndUpdateChargeTaxRecordInDB(LoanModel loan, CustomerJournalDto customerJournalDto, ChargeAndTaxModel chargeAndTaxModel) {
        // post the journal to peerless
        JournalResponseStatus responseStatus = postJournalEntry(customerJournalDto);
        chargeAndTaxModel.setJournalPosted(responseStatus.is_posting_success());
        chargeAndTaxModel.setChargeTaxResponseJson(responseStatus.getJournal_response_body());
        chargeAndTaxModel.setLastModifiedDate(LocalDateTime.now());
        chargeAndTaxModel.setLastModifiedBy(SYSTEM_NAME);
        chargeAndTaxModel.setCreatedById(loan.getCreatedById());
        ChargeAndTaxModel updatedChargeAndTaxModel = chargesAndTaxesRepository.save(chargeAndTaxModel);
        addJournalTransactionIdAndRecordIdToMap(responseStatus.getTransactionId(), updatedChargeAndTaxModel.getId());
        return responseStatus;

    }

    private CustomerJournalDto createCustomerJournal(LoanModel loan, String currency, CustomerJournalDto.CreditEntries creditEntry, CustomerJournalDto.DebitEntries debitEntry) {

        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(loan.getCreatedBy())
                .approvedBy(loan.getReviewedBy())
                .transactionCategory(TRANSACTION_CATEGORY) // 0 - means it's bank induced transaction
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(TRANSACTION_SUBSOURCE)
                .initiatedByBranchCode(loan.getInitiatorBranch())
                .approvedByBranchCode(loan.getReviewerBranch()) // need to change this
                .thirdPartySource(SYSTEM_NAME)
                .currencyCode(currency)
                .approvedDate(getUTCDateTimeStamp())
                .initiatedDate(getUTCDateTimeStamp())
                .valueDate(getUTCDateTimeStamp())
                .creditEntries(List.of(creditEntry))
                .debitEntries(List.of(debitEntry))
                .build();
        return customerJournalDto;
    }

    /**
     * Calculates tax charges associated with the loan for the event passed (event type {@link AccountEventEnum})
     * and post journals to peerless
     * @param loan
     * @param productResponseDto
     * @param eventName - {@link AccountEventEnum} e.g. Disbursement etc
     * @param accessToken
     * @throws JsonProcessingException
     */
    @Transactional
    public void applyUpfrontTaxDeductionsOnLoanDisbursed(final LoanModel loan, final LoanDisbursementModel disbursementModel, final ProductResponseDto productResponseDto,
                                                         AccountEventEnum eventName, final String accessToken) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  Iterate through all applied tax, calculate the tax amount charged, create a journal and add to the customerJournalList
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            double totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), CommonUtil.getNetPrincipleAfterEquityDeduction(loan));

                            // If totalPayableTax is > 0 then create a journal for the charge
                            if (totalPayableTax > 0) {
                                String currency = taxResponseBodyDto.getData().getCurrency();
                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                        .creditAmount(totalPayableTax)
                                        .creditNarration("Tax Payable:" + tax.getChargeName()
                                                + " on loan disbursement of " + currency + ". " + disbursementModel.getAmount())
                                        .creditAccountNumber(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code())
                                        .build();

                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                        .debitAmount(totalPayableTax)
                                        .debitNarration("Upfront tax charge for :" + tax.getChargeName()
                                                + " on loan disbursed of " + currency + ". " + disbursementModel.getAmount())
                                        .debitAccountNumber(loan.getDisburseAcct())
                                        .build();

                                // create a chargeAndTax object representing the transaction that will later be logged into the database
                                CustomerJournalDto customerJournalDto = createCustomerJournal(loan, currency, taxCreditEntry, taxDebitEntry);
                                ChargeAndTaxModel chargeAndTaxModel = createChargeObjectAppendToCollections(loan, disbursementModel, customerJournalDto, tax, taxResponseBodyDto.getData(), totalPayableTax);
                                postJournalAndUpdateChargeTaxRecordInDB(loan, customerJournalDto, chargeAndTaxModel);

                            }
                        });
            }
        }
    }

    private ChargeAndTaxModel createChargeObjectAppendToCollections(LoanModel loan, LoanDisbursementModel disbursementModel, CustomerJournalDto customerJournalDto, ChargesTaxesPenaltyDto charge, Object chargeResponseBodyDto, Double totalPayableCharge) {

        // create a charge object representing the transaction that will later be saved in database
        String journalRequestJson = null;
        try {
            journalRequestJson = objectMapper.writeValueAsString(customerJournalDto);
        } catch (JsonProcessingException exception) {
            log.error(exception.getLocalizedMessage());
        } // skips the conversion of object to json

        ChargeAndTaxModel chargeModel = new ChargeAndTaxModel();
        chargeModel.setChargeType(charge.getChargeType().name());
        chargeModel.setName(charge.getChargeName());
        chargeModel.setChargeAmountType(charge.getChargeType().name());
        chargeModel.setCharge(totalPayableCharge);
        chargeModel.setPercentCharge(String.valueOf(charge.getChargeValue()));
        if (chargeResponseBodyDto instanceof ChargeResponseBodyDto) {
            chargeModel.setLedger(((ChargeResponseBodyDto) chargeResponseBodyDto).getData().getCharge_impacted_ledgers().get(0).getLedger_code());
        } else if (chargeResponseBodyDto instanceof TaxResponseBodyDto) {
            chargeModel.setLedger(((TaxResponseBodyDto) chargeResponseBodyDto).getData().getTax_impacted_ledgers().get(0).getLedger_code());
        }
        if (chargeResponseBodyDto instanceof ChargeResponseBodyDto) {
            chargeModel.setDescription("Upfront " + charge.getChargeName()
                    + " on loan disbursement of " + charge.getCurrency() + ". " + CommonUtil.getNetPrincipleAfterEquityDeduction(loan));
        } else if (chargeResponseBodyDto instanceof TaxResponseBodyDto) {
            chargeModel.setDescription("Tax charge for :" + ((TaxResponseBodyDto) chargeResponseBodyDto).getData().getName());
        }
        chargeModel.setInitiateChargeDeduction(true);
        chargeModel.setJournalPosted(false);
        chargeModel.setChargeTaxRequestJson(journalRequestJson);
        chargeModel.setDisbursementTranchId(disbursementModel);
        chargeModel.setCreatedBy(SYSTEM_NAME);
        chargeModel.setCreatedById(loan.getReviewedById());
        chargeModel.setDateCreated(LocalDateTime.now());
        ChargeAndTaxModel chargeAndTaxModel = chargesAndTaxesRepository.save(chargeModel);

        return chargeAndTaxModel;
    }

    public double getTotalTaxAmountPerAccountEvent(final ProductResponseDto productResponseDto,
                                                   String eventName, double amount, final String accessToken) {

        double totalPayableTax = 0.00;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                totalPayableTax = chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes) && entry.getEvent().equalsIgnoreCase(eventName))
                        .mapToDouble((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            double payableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                            return payableTax;
                        }).sum();
            }
        }
        return totalPayableTax;
    }

    public double getTotalChargesAmountPerAccountEvent(final ProductResponseDto productResponseDto,
                                                       String eventName, double amount, final String accessToken) {

        double totalPayableCharges = 0.00;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                totalPayableCharges = chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName))
                        .mapToDouble((charge) -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            double payableCharge = calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), amount);
                            return payableCharge;
                        })
                        .sum();
            }
        }

        return totalPayableCharges;
    }

    public double getTotalTaxAppliedToChargesPerAccountEvent(final ProductResponseDto productResponseDto,
                                                             String eventName, double amount, final String accessToken) {

        double totalPayableTaxOnCharges = 0.00;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {

                for (ChargesTaxesPenaltyDto charge : chargeAndTaxResponseDto.getChargesTaxesPenalties()) {
                    if (charge.getApplicableType().equals(ChargeAndTaxApplicableType.Charges) && charge.getEvent().equalsIgnoreCase(eventName)) {
                        ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));

                        totalPayableTaxOnCharges = chargeResponseBodyDto.getData().getCharge_applicable_taxes().stream()
                                .mapToDouble((applicableTax) -> {
                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTax_id(), CommonUtil.prependBearerToAccessToken(accessToken));
                                    double payableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                                    return payableTax;
                                }).sum();
                    }
                }
            }
        }
        return totalPayableTaxOnCharges;
    }

    public Double calculateTotalPayableChargesOnLoan(Collection<ChargeResponseBodyDto.ResponseData.ChargeValue> chargeValues, Double principleAmount) {
        log.info("calculateTotalPayableChargesOnLoan() invoked");

        double totalCharge = 0.0000;

        for (ChargeResponseBodyDto.ResponseData.ChargeValue chargeValue : chargeValues) {
            String chargeType = chargeValue.getCharge_type().toLowerCase();
            ChargeType applicableAmountType = chargeValue.getCharge_amount_type();
            switch (chargeType) {
                case FIXED_CHARGE_TYPE -> {
                    double percentageValue = Double.parseDouble(chargeValue.getCharge_amount()) / 100;
                    double perIntervalChargeAmount = Double.parseDouble(chargeValue.getCharge_interval_value());
                    if (applicableAmountType.equals(ChargeType.Percent)) {

                        if (chargeValue.isCharge_interval()) {
                            int totalIntervals = (int) (principleAmount / perIntervalChargeAmount);
                            totalCharge += IntStream.range(0, totalIntervals)
                                    .mapToDouble(interval -> perIntervalChargeAmount * percentageValue)
                                    .sum();

                            totalCharge += (principleAmount % perIntervalChargeAmount) * percentageValue;
                        } else {
                            totalCharge += percentageValue * principleAmount;
                        }
                    } else {
                        if (chargeValue.isCharge_interval()) {
                            int totalIntervals = (int) (principleAmount / perIntervalChargeAmount);
                            totalCharge += totalIntervals * perIntervalChargeAmount;
                        } else {
                            totalCharge += Double.parseDouble(chargeValue.getCharge_amount());
                        }
                    }
                }
                case VARIABLE_CHARGE_TYPE -> {
                    if (principleAmount <= Double.parseDouble(chargeValue.getMinimum_transaction_value())) {
                        continue;
                    }

                    double perIntervalChargeAmount = Double.parseDouble(chargeValue.getCharge_interval_value());
                    double maximum_transaction_value = Double.parseDouble(chargeValue.getMaximum_transaction_value());
                    double minimum_transaction_value = Double.parseDouble(chargeValue.getMinimum_transaction_value());
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        double percentageValue = Double.parseDouble(chargeValue.getCharge_amount()) / 100;
                        if (chargeValue.isCharge_interval()) {
                            int totalIntervals = 0;
                            if (principleAmount > maximum_transaction_value) {
                                totalIntervals = (int) ((maximum_transaction_value - minimum_transaction_value) / perIntervalChargeAmount);
                            } else if ((principleAmount > minimum_transaction_value) && (principleAmount < maximum_transaction_value)) {
                                totalIntervals = (int) ((principleAmount - minimum_transaction_value) / perIntervalChargeAmount);
                            }
                            totalCharge += IntStream.range(0, totalIntervals)
                                    .mapToDouble(interval -> minimum_transaction_value * percentageValue)
                                    .sum();
                        } else {
                            totalCharge += percentageValue * (maximum_transaction_value - minimum_transaction_value);
                        }
                    } else {

                        if (chargeValue.isCharge_interval()) {
                            int totalIntervals = 0;
                            if (principleAmount > maximum_transaction_value) {
                                totalIntervals = (int) ((maximum_transaction_value - minimum_transaction_value) / perIntervalChargeAmount);
                            } else if ((principleAmount > minimum_transaction_value) && (principleAmount < maximum_transaction_value)) {
                                totalIntervals = (int) ((principleAmount - minimum_transaction_value) / perIntervalChargeAmount);
                            }
                            totalCharge += totalIntervals * Double.parseDouble(chargeValue.getCharge_amount());
                        } else {
                            totalCharge += Double.parseDouble(chargeValue.getCharge_amount());
                        }
                    }
                }
                case COMPARE_CHARGE_TYPE -> {
                    double percentageValue = Double.parseDouble(chargeValue.getCompare_charge_percentage_value()) / 100;
                    double chargeAmount = Double.parseDouble(chargeValue.getCompare_charge_currency_value());
                    double computedPercentageCharge = (percentageValue * principleAmount);
                    if (chargeValue.getCompare_charge_parameter().equalsIgnoreCase(LARGEST_OF_COMPARE_PARAMETER)) {
                        totalCharge += Math.max(computedPercentageCharge, chargeAmount);
                    } else {
                        totalCharge += Math.min(computedPercentageCharge, chargeAmount);
                    }
                }
            }
        }
        return totalCharge;
    }


    public Double calculateTotalPayableTaxChargeOnLoan(Collection<TaxResponseBodyDto.TaxData.TaxValue> applicableTaxValues, Double principleAmount) {
        log.info("calculateTotalPayableTaxChargeOnLoan() invoked");

        double totalTax = 0.0000;

        for (TaxResponseBodyDto.TaxData.TaxValue taxValue : applicableTaxValues) {
            String taxType = taxValue.getTax_type().toLowerCase();
            ChargeType applicableAmountType = taxValue.getTax_amount_type();
            switch (taxType) {
                case FIXED_TAX_TYPE -> {
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        double percentageValue = Double.parseDouble(taxValue.getTax_amount()) / 100;

                        if (taxValue.isTax_interval()) {
                            double perIntervalTaxAmount = Double.parseDouble(taxValue.getTax_interval_value());
                            int totalIntervals = (int) (principleAmount / perIntervalTaxAmount);
                            totalTax += IntStream.range(0, totalIntervals)
                                    .mapToDouble(interval -> perIntervalTaxAmount * percentageValue)
                                    .sum();

                            totalTax += (principleAmount % perIntervalTaxAmount) * percentageValue;
                        } else {
                            totalTax += percentageValue * principleAmount;
                        }
                    } else {
                        if (taxValue.isTax_interval()) {
                            double perIntervalTaxAmount = Double.parseDouble(taxValue.getTax_interval_value());
                            int totalIntervals = (int) (principleAmount / perIntervalTaxAmount);
                            totalTax += totalIntervals * perIntervalTaxAmount;
                        } else {
                            totalTax += Double.parseDouble(taxValue.getTax_amount());
                        }
                    }
                }
                case VARIABLE_TAX_TYPE -> {
                    if (principleAmount <= Double.parseDouble(taxValue.getMinimum_transaction_value())) {
                        continue;
                    }

                    double perIntervalTaxAmount = Double.parseDouble(taxValue.getTax_amount());
                    double maximum_transaction_value = Double.parseDouble(taxValue.getMaximum_transaction_value());
                    double minimum_transaction_value = Double.parseDouble(taxValue.getMinimum_transaction_value());
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        double percentageValue = Double.parseDouble(taxValue.getTax_amount()) / 100;
                        if (taxValue.isTax_interval()) {
                            int totalIntervals = 0;
                            if (principleAmount > maximum_transaction_value) {
                                totalIntervals = (int) ((maximum_transaction_value - minimum_transaction_value) / perIntervalTaxAmount);
                            } else if ((principleAmount > minimum_transaction_value) && (principleAmount < maximum_transaction_value)) {
                                totalIntervals = (int) ((principleAmount - minimum_transaction_value) / perIntervalTaxAmount);
                            }
                            totalTax += IntStream.range(0, totalIntervals)
                                    .mapToDouble(interval -> minimum_transaction_value * percentageValue)
                                    .sum();
                        } else {
                            totalTax += percentageValue * (maximum_transaction_value - minimum_transaction_value);
                        }
                    } else {

                        if (taxValue.isTax_interval()) {
                            int totalIntervals = 0;
                            if (principleAmount > maximum_transaction_value) {
                                totalIntervals = (int) ((maximum_transaction_value - minimum_transaction_value) / perIntervalTaxAmount);
                            } else if ((principleAmount > minimum_transaction_value) && (principleAmount < maximum_transaction_value)) {
                                totalIntervals = (int) ((principleAmount - minimum_transaction_value) / perIntervalTaxAmount);
                            }
                            totalTax += totalIntervals * perIntervalTaxAmount;
                        } else {
                            totalTax += Double.parseDouble(taxValue.getTax_amount());
                        }
                    }
                }
                case COMPARE_TAX_TYPE -> {
                    double percentageValue = Double.parseDouble(taxValue.getCompare_tax_percentage_value()) / 100;
                    double computedPercentageCharge = (percentageValue * principleAmount);
                    totalTax += Math.max(computedPercentageCharge, Double.parseDouble(taxValue.getTax_amount()));
                }
            }
        }
        return totalTax;
    }

    /**
     * Logs an entry into the loan_disbursement_details table to track the disbursement event.
     * This event will always be created before the loan is disbursed
     *
     * @param loan
     * @param accountingEntry
     * @param customerJournalRequest
     */
    @Transactional
    public LoanModel saveLoanDisbursementDetails(LoanModel loan, AccountingEntryDto accountingEntry,
                                                 final String customerJournalRequest) {
        DisburseLoanDetailsModel disburseLoanDetailsModel = createDisburseLoanDetailsModelObject(loan,
                customerJournalRequest);

        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        loan.setDisbursementAccountLedgerId(accountingEntry.getDebitLedger().getId().toString());
        loan.setDisburseLoanDetailsCollection(disburseLoanDetailsModels);
        loanModel = loanRepository.save(loan);
        return loanModel;
    }

    /**
     * Creates a journal entry on /postJournal API endpoint
     *
     * @param customerJournalDto - the journal object to be sent as payload
     */
    public JournalResponseStatus postJournalEntry(CustomerJournalDto customerJournalDto) {

        JournalResponseStatus journalResponseStatus = null;
        String errors = null;
        try {
            log.info("postJournalEntry() invoked with payload: {}", objectMapper.writeValueAsString(customerJournalDto));

            ResponseEntity<String> customerJournalDtoResponse = customerJournalCreatorClient.createCustomerJournalEntry(customerJournalDto);

            JsonNode journalResponseNode = getJsonNode(customerJournalDtoResponse);

            log.info("postJournalEntry() received response: {}", customerJournalDtoResponse.getBody());

            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            String errorMessage = journalResponseNode.has("ErrorMessage") ? "ErrorMessage" : "errorMessage";
            String value = journalResponseNode.has("Value") ? "Value" : "value";
            String transactionId = journalResponseNode.has("TransactionId") ? "TransactionId" : "transactionId";
            String journalTransactionId = null;

            if (journalResponseNode.get(isSuccessLabel).asBoolean()) {
                journalTransactionId = journalResponseNode.get(value).get(transactionId).asText();
                log.info("Journal posted successfully: Success code: {} Response Message Body: {}", customerJournalDtoResponse.getStatusCode(), customerJournalDtoResponse.getBody());
            } else {
                errors = journalResponseNode.get(errorMessage).asText();
                log.error("An error occurred while trying to post journal transaction: Exception details: {}", errors);
                throw new InternalErrorException("An error occurred while trying to post journal transaction: Exception details: " + errors);
            }
            journalResponseStatus = JournalResponseStatus.builder()
                    .transactionId(journalTransactionId)
                    .is_posting_success(journalResponseNode.get(isSuccessLabel).asBoolean())
                    .journal_response_body(journalResponseNode.toString())
                    .error_message(errors)
                    .build();

        } catch (Exception exception) {
            log.error("An error occurred while trying to post journal transaction: Exception details: {}", (StringUtils.isEmpty(errors) ? exception.getLocalizedMessage() : errors));
            throw new InternalErrorException("An error occurred while trying to post journal transaction: Exception details: " + (StringUtils.isEmpty(errors) ? exception.getLocalizedMessage() : errors));
        }
        return journalResponseStatus;
    }

    /**
     * Initiates reversal
     * of all successful transactions whenever an exceptions gets thrown during transaction execution or journal posting
     *
     * @return
     */
    private void initiateJournalTransactionsReversal() {
        log.info("Initiating the reversal of the following journal transactions: ", journalTransactionsMap.values());
        for (Map.Entry<UUID, String> transaction : journalTransactionsMap.entrySet()) {
            JournalTransactionReversalDto journalTransactionReversalDto = JournalTransactionReversalDto.builder()
                    .transactionId(transaction.getValue())
                    .modifiedBy(SYSTEM_NAME)
                    .build();
            JournalResponseStatus responseStatus = reverseJournalTransaction(journalTransactionReversalDto);
            if (responseStatus.is_posting_success()) {
                if (chargesAndTaxesRepository.findById(transaction.getKey()).isPresent()) {
                    ChargeAndTaxModel chargeAndTaxModel = chargesAndTaxesRepository.findById(transaction.getKey()).get();
                    chargeAndTaxModel.setTransactionReversed(true);
                    chargeAndTaxModel.setTransactionResponseBody(responseStatus.getJournal_response_body());
                    chargeAndTaxModel.setLastModifiedBy(SYSTEM_NAME);
                    chargeAndTaxModel.setLastModifiedDate(LocalDateTime.now());
                    chargesAndTaxesRepository.save(chargeAndTaxModel);
                } else if (loanDisbursementDetailsRepository.findById(transaction.getKey()).isPresent()) {
                    DisburseLoanDetailsModel disburseLoanDetailsModel = loanDisbursementDetailsRepository.findById(transaction.getKey()).get();
                    disburseLoanDetailsModel.setTransactionReversed(true);
                    disburseLoanDetailsModel.setTransactionReversalBody(responseStatus.getJournal_response_body());
                    disburseLoanDetailsModel.setLastModifiedBy(SYSTEM_NAME);
                    disburseLoanDetailsModel.setLastModifiedDate(LocalDateTime.now());
                    loanDisbursementDetailsRepository.save(disburseLoanDetailsModel);
                } else if (equityContributionRepository.findById(transaction.getKey()).isPresent()) {
                    EquityContributionModel equityContributionModel = equityContributionRepository.findById(transaction.getKey()).get();
                    equityContributionModel.setTransactionReversalBody(responseStatus.getJournal_response_body());
                    equityContributionModel.setTransactionReversed(true);
                    equityContributionModel.setLastModifiedBy(SYSTEM_NAME);
                    equityContributionModel.setLastModifiedDate(LocalDateTime.now());
                    equityContributionRepository.save(equityContributionModel);
                }
            }
            journalTransactionsMap.remove(transaction.getKey()); // removes entry from the map upon successful reversal
        }
    }

    /**
     * creates journal request object required while posting the journal to /postJournal API
     *
     * @param loan - the Loan Object
     * @return @{@link CustomerJournalDto}
     */
    public CustomerJournalDto createCustomerLoanDisbursementJournalDtoObject(final LoanModel loan, final String debitAccountNumber) {

        // minus equity contribution if the loan requires equity contribution
        double principleAmount = CommonUtil.getNetPrincipleAfterEquityDeduction(loan);

        // deducting the equity contribution from the principal amount before disbursment
        if (loan.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING) && loan.getDisburseAmount() != null) {
                principleAmount = loan.getDisburseAmount().doubleValue();
        } else {

            if(loan.getEquityContribution() != null && loan.getEquityContribution().intValue() > 0){
                principleAmount = loan.getPrincipal().doubleValue() - ((loan.getEquityContribution().doubleValue() / 100.00) * loan.getPrincipal().doubleValue());
            }
        }

        // We are crediting the customer's bank account
        String receipientAccountNumber = isDisbursementToOtherCustomerAccount(loan) ? loan.getOtherAcctNo() : loan.getDisburseAcct();
        CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                .creditAmount(principleAmount)
                .creditAccountNumber(receipientAccountNumber)
                .creditNarration("Receiving loan amount of " + loan.getCurrency() + ". " + principleAmount + " " +
                        " for loan applied")
                .build();

        // We are debiting the bank's account
        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAmount(principleAmount)
                .debitAccountNumber(debitAccountNumber)
                .debitNarration("Loan disbursement of amount " + loan.getCurrency() + ". " + principleAmount + " to customer " +
                        "-Name:" + (isDisbursementToOtherCustomerAccount(loan) ? loan.getDisbursementAccountSource().name() : loan.getCustomerName()) + " accountNumber: " + receipientAccountNumber)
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
                .initiatedDate(getUTCDateTimeStamp())
                .currencyCode(loan.getCurrency())
                .approvedDate(getUTCDateTimeStamp())
                .valueDate(getUTCDateTimeStamp())
                .creditEntries(List.of(creditEntries))
                .debitEntries(List.of(debitEntries))
                .build();

        return customerJournalDto;
    }


    /**
     * Initiate the reversal of a journal transaction
     *
     * @param journalTransactionReversalDto - request payload containing transactionId, and id of the request initiator
     */
    public JournalResponseStatus reverseJournalTransaction(JournalTransactionReversalDto journalTransactionReversalDto) {

        JournalResponseStatus journalResponseStatus = null;

        try {
            log.info("reverseJournalTransaction() invoked with payload: {} to reverse the transaction", objectMapper.writeValueAsString(journalTransactionReversalDto));

            ResponseEntity<String> journalReversalResponse = journalTransactionReversalClient.reverseJournalTransaction(journalTransactionReversalDto);

            JsonNode journalResponseNode = getJsonNode(journalReversalResponse);
            String errorMessage = journalResponseNode.has("ErrorMessage") ? "ErrorMessage" : "errorMessage";
            String value = journalResponseNode.has("Value") ? "Value" : "value";
            String transactionId = journalResponseNode.has("TransactionId") ? "TransactionId" : "transactionId";
            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            String errors = null;
            String journalTransactionId = null;

            if (journalResponseNode.get(isSuccessLabel).asBoolean()) {
                journalTransactionId = journalResponseNode.get(value).get(transactionId).asText();
                log.info("Journal transaction reversal request for transactionId: {} was successful: Success code: {} Response Message Body: {}", journalTransactionReversalDto.getTransactionId(), journalReversalResponse.getStatusCode(), journalReversalResponse.getBody());
            } else {
                errors = journalResponseNode.get(errorMessage).asText();
            }
            journalResponseStatus = JournalResponseStatus.builder()
                    .transactionId(journalTransactionId)
                    .is_posting_success(journalResponseNode.get(isSuccessLabel).asBoolean())
                    .journal_response_body(getConvertedString(journalResponseNode))
                    .error_message(errors)
                    .build();

        } catch (Exception exception) {
            log.error("An error occurred while trying initiate journal transaction reversal for transactionId: {} Exception Details {}", journalTransactionReversalDto.getTransactionId(), exception.getLocalizedMessage());
            throw new InternalErrorException("An error occurred while trying initiate journal transaction reversal for transactionId: " + journalTransactionReversalDto.getTransactionId() + " Exception Details" + exception.getLocalizedMessage());
        }
        return journalResponseStatus;
    }
    /**
     * creates journal for a tranch disbursement
     *
     * @param loan - the Loan Object
     * @return @{@link CustomerJournalDto}
     */
    public CustomerJournalDto createCustomerLoanTrancheDisbursementJournalDtoObject(final LoanModel loan, Double tranchPrincipalAmt, final String debitAccountNumber) {

        // We are crediting the customer's bank account
        String recipientAccountNumber = isDisbursementToOtherCustomerAccount(loan) ? loan.getOtherAcctNo() : loan.getDisburseAcct();
        CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                .creditAmount(tranchPrincipalAmt)
                .creditAccountNumber(recipientAccountNumber)
                .creditNarration("Tranches Disbursement | For Loan ID "+loan.getLoanId()+" | Loan amount: " + loan.getCurrency() + ". " + tranchPrincipalAmt)
                .build();

        // We are debiting the bank's account
        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAmount(tranchPrincipalAmt)
                .debitAccountNumber(debitAccountNumber)
                .debitNarration("Tranches Disbursement | For Loan ID "+loan.getLoanId()+" | Loan amount:" + loan.getCurrency() + ". " + tranchPrincipalAmt + " to customer:" + (isDisbursementToOtherCustomerAccount(loan) ? loan.getDisbursementAccountSource().name() : loan.getCustomerName()) + " accountNumber: " + recipientAccountNumber)
                .build();

        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(loan.getCreatedBy())
                .approvedBy(loan.getReviewedBy())
                .transactionCategory(TRANSACTION_CATEGORY)
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(TRANSACTION_SUBSOURCE)
                .initiatedByBranchCode(loan.getInitiatorBranch())
                .approvedByBranchCode(loan.getReviewerBranch())
                .thirdPartySource(SYSTEM_NAME)
                .initiatedDate(getUTCDateTimeStamp())
                .currencyCode(loan.getCurrency())
                .approvedDate(getUTCDateTimeStamp())
                .valueDate(getUTCDateTimeStamp())
                .creditEntries(List.of(creditEntries))
                .debitEntries(List.of(debitEntries))
                .build();

        return customerJournalDto;
    }
    /**
     * creates the Loan-Details-Model Object that's required in the invoking method
     * for persisting into the database
     *
     * @param loan - the Loan Object
     * @return
     */
    public DisburseLoanDetailsModel createDisburseLoanDetailsModelObject(final LoanModel loan,
                                                                         final String customerJournalRequest) {
        DisburseLoanDetailsModel disburseLoanDetailsModel = new DisburseLoanDetailsModel();
        disburseLoanDetailsModel.setLoanId(loan);
        disburseLoanDetailsModel.setApprovedBy(loan.getReviewer());
        disburseLoanDetailsModel.setDisbursementMethod(loan.getDisburseMethod().name());
        disburseLoanDetailsModel.setApprovedById(loan.getReviewedById());
        disburseLoanDetailsModel.setCreatedBy(loan.getCreatedBy());
        disburseLoanDetailsModel.setCreatedById(loan.getCreatedById());
        disburseLoanDetailsModel.setDateCreated(LocalDateTime.now());
        disburseLoanDetailsModel.setApprovedDate(loan.getReviewedDate() != null && loan.getReviewedDate().toLocalDateTime() != null ? loan.getReviewedDate().toLocalDateTime() : null);
        disburseLoanDetailsModel.setTenantId(loan.getTenantId());
        disburseLoanDetailsModel.setDisbursementSuccess(false); // since the actual journal posting is yet to happen
        disburseLoanDetailsModel.setJournal_request_body(customerJournalRequest);
        disburseLoanDetailsModel.setJournal_response_body(null);
        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        return disburseLoanDetailsModel;
    }



    private void addJournalTransactionIdAndRecordIdToMap(String transactionId, UUID disbursementId) {
        journalTransactionsMap.put(disbursementId, transactionId);
    }

    private String getConvertedString(JsonNode journalResponseNode) {
        String journalResponseJsonString = "";
        try {
            journalResponseJsonString = objectMapper.writeValueAsString(journalResponseNode);
        } catch (JsonProcessingException exception) {
            log.error("Exception occurred while converting customerJournalResponseDto Object to a json string" + exception.getMessage());
        }
        return journalResponseJsonString;
    }

    private JsonNode getJsonNode(ResponseEntity<String> customerJournalDtoResponse) {
        JsonNode journalResponseNode;
        try {
            journalResponseNode = objectMapper.readTree(customerJournalDtoResponse.getBody());
        } catch (Exception exception) {
            throw new UnProcessableEntityException("An error occurred while " +
                    "reading journal response . Exception details: " + exception.getMessage());
        }
        return journalResponseNode;
    }

    private String getCustomerJournalString(Object customerJournal) {
        String customerJournalRequestString = "";
        try {
            customerJournalRequestString = objectMapper.writeValueAsString(customerJournal);
        } catch (JsonProcessingException exception) {
            log.error("Exception occurred while converting customerJournalDto Object to a json string" + exception.getMessage());
        }
        return customerJournalRequestString;
    }
}
