package com.bazaratech.seabaas.corporate.services;

import com.bazaratech.seabaas.client.account.AccountResponseDto;
import com.bazaratech.seabaas.client.account.AccountRetrieverClient;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.journal.CustomerJournalCreatorClient;
import com.bazaratech.seabaas.client.journal.JournalTransactionReversalClient;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.models.*;
import com.bazaratech.seabaas.corporate.repository.CorporateDisbursementTranchesRepository;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ChargesTaxesPenaltyDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.JournalTransactionReversalDto;
import com.bazaratech.seabaas.dto.response.ChargeResponseBodyDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.dto.response.ProductChargeAndTaxResponseBodyDto;
import com.bazaratech.seabaas.dto.response.TaxResponseBodyDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.ChargeAndTaxApplicableType;
import com.bazaratech.seabaas.enums.ChargeType;
import com.bazaratech.seabaas.enums.DisbursementAccountSourceEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.bazaratech.seabaas.model.ChargeAndTaxModel;
import com.bazaratech.seabaas.model.DisburseLoanDetailsModel;
import com.bazaratech.seabaas.model.EquityContributionModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.ChargesAndTaxesRepository;
import com.bazaratech.seabaas.repository.EquityContributionRepository;
import com.bazaratech.seabaas.repository.LoanDisbursementDetailsRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static com.bazaratech.seabaas.constants.Constants.COMPARE_CHARGE_TYPE;
import static com.bazaratech.seabaas.constants.Constants.COMPARE_TAX_TYPE;
import static com.bazaratech.seabaas.constants.Constants.FIXED_CHARGE_TYPE;
import static com.bazaratech.seabaas.constants.Constants.FIXED_TAX_TYPE;
import static com.bazaratech.seabaas.constants.Constants.LARGEST_OF_COMPARE_PARAMETER;
import static com.bazaratech.seabaas.constants.Constants.SYSTEM_NAME;
import static com.bazaratech.seabaas.constants.Constants.TRANSACTION_CATEGORY;
import static com.bazaratech.seabaas.constants.Constants.TRANSACTION_SOURCE;
import static com.bazaratech.seabaas.constants.Constants.TRANSACTION_SUBSOURCE;
import static com.bazaratech.seabaas.constants.Constants.VARIABLE_CHARGE_TYPE;
import static com.bazaratech.seabaas.constants.Constants.VARIABLE_TAX_TYPE;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;


@Service
@Slf4j
public class CorporateLoanDisbursementService {

    private final LoanRepository corporateLoanRepository;
    private final LoanDisbursementDetailsRepository corporateLoanDisbursementDetailRepository;
    private final RetrieveProductDetails productDetails;
    private final CustomerJournalCreatorClient customerJournalCreatorClient;
    private final JournalTransactionReversalClient journalTransactionReversalClient;
    private final ObjectMapper objectMapper;
    private final ChargeDetailRetriever chargeDetailsRetriever;
    private final TaxDetailRetriever taxDetailRetriever;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final ChargesAndTaxesRepository chargesAndTaxesRepository;
    private final EquityContributionRepository corporateEquityContributionRepository;
    private final CorporateDisbursementTranchesRepository corporateDisbursementTranchesRepository;
    // Note::  Key => holds the 'id' of the charge/tax in charge_tax_table, and
    // Value => hold the transactionId returned upon successful journal posting
    Map<UUID, String> journalTransactionsMap = new ConcurrentHashMap<>();
    private AccountRetrieverClient accountRetrieverClient;
    private LoanModel loanModel;

    @Autowired
    public CorporateLoanDisbursementService(final LoanRepository corporateLoanRepository, final RetrieveProductDetails productDetails, final ChargeDetailRetriever chargeDetailsRetriever,
                                            final CustomerJournalCreatorClient customerJournalCreatorClient, final ObjectMapper objectMapper,
                                            final TaxDetailRetriever taxDetailRetriever, final ChargesAndTaxesRepository chargesAndTaxesRepository, final AccountRetrieverClient accountRetrieverClient,
                                            final JournalTransactionReversalClient journalTransactionReversalClient, final EquityContributionRepository corporateEquityContributionRepository,
                                            final LoanDisbursementDetailsRepository loanDisbursementDetailRepository, final RetrieveUserDetailsService retrieveUserDetailsService,
                                            final CorporateDisbursementTranchesRepository corporateDisbursementTranchesRepository) {
        this.corporateLoanRepository = corporateLoanRepository;
        this.productDetails = productDetails;
        this.objectMapper = objectMapper;
        this.chargeDetailsRetriever = chargeDetailsRetriever;
        this.taxDetailRetriever = taxDetailRetriever;
        this.customerJournalCreatorClient = customerJournalCreatorClient;
        this.chargesAndTaxesRepository = chargesAndTaxesRepository;
        this.journalTransactionReversalClient = journalTransactionReversalClient;
        this.corporateLoanDisbursementDetailRepository = loanDisbursementDetailRepository;
        this.accountRetrieverClient = accountRetrieverClient;
        this.corporateEquityContributionRepository = corporateEquityContributionRepository;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.corporateDisbursementTranchesRepository = corporateDisbursementTranchesRepository;
    }

    /**
     * Invokes /postJournal API provided by peerless team to disburse the loan into provided customer primary account number
     *
     * @param loan        - the Loan Object
     * @param accessToken - accessToken
     * @return
     */
    @Transactional
    public boolean disburseLoanToCustomer(final LoanModel loan, final String accessToken) {

        boolean isDisbursementSuccess = false;
        AccountEventEnum eventName = AccountEventEnum.Disbursement;
        JournalResponseStatus journalResponse = null;
        log.info("disburseLoanToCustomer started. ");
        try {

            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.Disbursement);

            if (accountingEntry.isEmpty()) {
                throw new BadRequestException("Account Event 'Disbursement' is missing in the " +
                        " accountingEntries for the loan product ID [" + loan.getProductId() + "]");
            } else if (accountingEntry.get().getDebitLedger() == null || accountingEntry.get().getDebitLedger().getAccountNumber() == null) {
                throw new BadRequestException("Debit Ledger or Debit AccountNumber is missing in the " +
                        " accountingEntries for the loan product ID [" + loan.getProductId() + "]");
            }

            // deduct equity contributions from customer's repayment account if the loan requires borrower to contribute part of the loan inform of equity
            transferEquityContributionAmount(loan);
            Double principleAmount = getNewPrincipleAfterEquityDeduction(loan);

            CustomerJournalDto customerJournalRequestDto = createCustomerLoanDisbursementJournalDtoObject(loan, accountingEntry.get().getDebitLedger().getAccountNumber());
            String customerJournalRequestString = getCustomerJournalString(customerJournalRequestDto);

            // logs the loan disbursement details into the disburse_loan_details table and sets the is_disbursed_successful to 'false'
            loanModel = saveLoanDisbursementDetails(loan, accountingEntry, customerJournalRequestString);

            // post journal for loan disbursement to peerless
            journalResponse = postJournalEntry(customerJournalRequestDto);
            UUID disbursementId = loanModel.getDisburseLoanDetailsCollection().stream().findFirst().get().getId();
            if (corporateLoanDisbursementDetailRepository.findById(disbursementId).isPresent()) {
                DisburseLoanDetailsModel disburseLoanDetailModel = corporateLoanDisbursementDetailRepository.findById(disbursementId).get();
                disburseLoanDetailModel.setDisbursementSuccess(journalResponse.is_posting_success());
                disburseLoanDetailModel.setJournal_response_body(journalResponse.getJournal_response_body());
                disburseLoanDetailModel.setLastModifiedDate(LocalDateTime.now());
                corporateLoanDisbursementDetailRepository.save(disburseLoanDetailModel);
                addJournalTransactionIdAndRecordIdToMap(journalResponse.getTransactionId(), disbursementId);
            }
            if (journalResponse.is_posting_success()) {
                // calculate and apply upfront charge deductions on loan
                applyUpfrontChargeDeductionsOnLoanDisbursed(loan, productResponseDto, null, eventName, accessToken, principleAmount);
                // calculate and apply upfront tax deductions on loan
                applyUpfrontTaxDeductionsOnLoanDisbursed(loan, productResponseDto, null, eventName, accessToken, principleAmount);
            }
            loanModel.setStatus(LoanStatus.DISBURSED);
            loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
            loanModel.setApplicationStage(LoanActivityState.PERFORMING);
            loanModel.setIsLoanRequest(false);
            loanModel.setIsLoanRecord(true);
            corporateLoanRepository.save(loanModel);
            isDisbursementSuccess = true;
        } catch (Exception exception) {
            log.error("loan disbursement error: ", exception);
            initiateJournalTransactionsReversal();
            throw new InternalErrorException(exception.getMessage());
        }
        return isDisbursementSuccess;
    }

    public boolean disburseLoanInTranchesToCustomer(LoanModel loan, String accessToken) {

        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, accessToken);

        boolean isDisbursementSuccess = false;
        AccountEventEnum eventName = AccountEventEnum.Disbursement;
        JournalResponseStatus journalResponse = null;
        log.info("disburseLoanToCustomer started. ");
        try {

            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.Disbursement);

            if (accountingEntry.isEmpty()) {
                throw new BadRequestException("Account Event 'Disbursement' missing on accountingEntries for loan product ID [" + loan.getProductId() + "]");
            } else if (accountingEntry.get().getDebitLedger() == null || accountingEntry.get().getDebitLedger().getAccountNumber() == null) {
                throw new BadRequestException("Debit Ledger or Debit AccountNumber missing on accountingEntries for loan product ID [" + loan.getProductId() + "]");
            }

            //TODO:deduct equity contributions from customer's repayment account if the loan requires borrower to contribute part of the loan inform of equity
            transferEquityContributionAmount(loan);

            Optional<CorporateDisbursementTranchesModel> optionalTrancheModel = loan.getDisbursementTranches().stream().filter(tranch -> !tranch.isDisbursed() && tranch.getScheduledDisbursementDate().toLocalDate().isEqual(LocalDate.now())).findFirst();
            double tranchDisbursementAmount;
            double loanPrincipleAmount;
            if (optionalTrancheModel.isPresent()) {
                CorporateDisbursementTranchesModel tranchModel = optionalTrancheModel.get();
                // minus equity contribution if the loan requires equity contribution
                loanPrincipleAmount = getNewPrincipleAfterEquityDeduction(loan);
                // get the percentage principal amount to disburse
                tranchDisbursementAmount = (tranchModel.getPercentage() / 100.00) * loanPrincipleAmount;
                CustomerJournalDto customerJournalRequestDto = createCustomerLoanTrancheDisbursementJournalDtoObject(loan, tranchDisbursementAmount, accountingEntry.get().getDebitLedger().getAccountNumber());
                String customerJournalRequestString = getCustomerJournalString(customerJournalRequestDto);
                tranchModel.setJournal_request_body(customerJournalRequestString);
                tranchModel.setLastModifiedById(userProfile.getId());
                tranchModel.setLastModifiedBy(userProfile.getUsername());
                tranchModel.setLastModifiedDate(LocalDateTime.now());

                tranchModel = corporateDisbursementTranchesRepository.save(tranchModel);

                // post journal for tranches disbursement to peerless
                journalResponse = postJournalEntry(customerJournalRequestDto);
                UUID tranchDisbursementId = tranchModel.getTranchId();
                if (corporateDisbursementTranchesRepository.findById(tranchDisbursementId).isPresent()) {
                    tranchModel.setDisbursed(journalResponse.is_posting_success());
                    tranchModel.setJournal_response_body(journalResponse.getJournal_response_body());
                    tranchModel.setLastModifiedDate(LocalDateTime.now());
                    corporateDisbursementTranchesRepository.save(tranchModel);
                    addJournalTransactionIdAndRecordIdToMap(journalResponse.getTransactionId(), tranchDisbursementId);
                }
                if (journalResponse.is_posting_success()) {
                    // calculate and apply upfront charge deductions on loan
                    applyUpfrontChargeDeductionsOnLoanDisbursed(loan, productResponseDto, null, eventName, accessToken, tranchDisbursementAmount);
                    // calculate and apply upfront tax deductions on loan
                    applyUpfrontTaxDeductionsOnLoanDisbursed(loan, productResponseDto, null, eventName, accessToken, tranchDisbursementAmount);
                }
                if (loan.getDisbursementTranches().stream().anyMatch(tranch -> !tranch.isDisbursed())) {
                    loanModel.setStatus(LoanStatus.DISBURSED);
                    loanModel.setApplicationStage(LoanActivityState.PERFORMING);
                    loanModel.setIsLoanRequest(false);
                    loanModel.setIsLoanRecord(true);
                } else {
                    loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
                }
                corporateLoanRepository.save(loanModel);
                isDisbursementSuccess = true;
            }
        } catch (Exception exception) {
            log.error("loan disbursement error: ", exception);
            initiateJournalTransactionsReversal();
            throw new InternalErrorException(exception.getMessage());
        }
        return isDisbursementSuccess;
    }

    private void transferEquityContributionAmount(LoanModel loan) {
        log.info("transferEquityContributionAmount() started");
        JournalResponseStatus journalResponse;
        try {
            if ((loan.getEquityContribution() != null && loan.getEquityContribution().intValue() > 0) && isDisbursementToOtherCustomerAccount(loan)) {
                ResponseEntity<AccountResponseDto> accountdetails = accountRetrieverClient.fetchAccountDetails(loan.getRepaymentAcct());

                if (accountdetails.getBody() == null || accountdetails.getBody().getValue() == null ||
                        accountdetails.getBody().getValue().getClearedBalance() == null) {
                    throw new UnProcessableEntityException("Exception occurred while processing the account balance. Account response is missing account balance attribute");
                }
                if (accountdetails.getBody().getValue().getClearedBalance() < 1) {
                    String msg = String.format("Insufficient balance. Equity contribution amount of %s must be available in the account: ", loan.getRepaymentAcct());
                    log.info(msg);
                    throw new NotFoundException(msg);
                } else {

                    Double equityAmount = (loan.getPrincipal().doubleValue() * (loan.getEquityContribution().doubleValue() / 100));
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
                    equityContributionModel.setLoanId(loan);
                    equityContributionModel.setJournal_request_body(getCustomerJournalString(customerJournalDto));
                    equityContributionModel.setJournal_response_body(journalResponse.getJournal_response_body());
                    equityContributionModel.setDateCreated(LocalDateTime.now());
                    equityContributionModel.setCreatedBy(SYSTEM_NAME);
                    equityContributionModel.setCreatedById(loan.getReviewedById());
                    equityContributionModel.setTransactionSuccess(journalResponse.is_posting_success());
                    equityContributionModel.setTransactionReversed(false);
                    EquityContributionModel updatedModel = corporateEquityContributionRepository.save(equityContributionModel);
                    journalTransactionsMap.put(updatedModel.getId(), journalResponse.getTransactionId());
                    log.info("Equity contribution of amount:{} deducted successfully from customer's repayment account " + equityAmount);
                }
            }
        } catch (Exception exception) {
            log.error("Exception occurred: Exception details " + exception.getLocalizedMessage());
            throw new InternalErrorException(exception.getLocalizedMessage());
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
    public void applyUpfrontChargeDeductionsOnLoanDisbursed(final LoanModel loan, final ProductResponseDto productResponseDto,
                                                            CorporateDisbursementTranchesModel disbursementTrancheModel,
                                                            AccountEventEnum eventName, final String accessToken, Double principalAmount) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((charge) -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), prependBearerToAccessToken(accessToken));
                            double totalPayableCharge = calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), principalAmount);

                            // If charge is > 0 then create a journal for the charge
                            if (totalPayableCharge > 0) {
                                String currency = chargeResponseBodyDto.getData().getCurrency();
                                CustomerJournalDto.CreditEntries chargeCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                        .creditAmount(totalPayableCharge)
                                        .creditNarration("Upfront charges for :" + charge.getChargeName()
                                                + " on loan disbursement of " + currency + ". " + principalAmount)
                                        .creditAccountNumber(chargeResponseBodyDto.getData().getCharge_impacted_ledgers().get(0).getLedger_code())
                                        .build();

                                // create debit entry - that will later be posted to the journal
                                CustomerJournalDto.DebitEntries chargeDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                        .debitAmount(totalPayableCharge)
                                        .debitNarration("Upfront charge deduction for :" + charge.getChargeName()
                                                + " on loan disbursed of " + currency + ". " + principalAmount)
                                        .debitAccountNumber(loan.getDisburseAcct())
                                        .build();

                                // create a chargeAndTax object representing the transaction that will later be logged into the database
                                CustomerJournalDto customerJournalDto = createCustomerJournal(loan, currency, chargeCreditEntry, chargeDebitEntry);
                                ChargeAndTaxModel chargeAndTaxModel = createChargeObjectAppendToCollections(loan, principalAmount, disbursementTrancheModel, customerJournalDto, charge, chargeResponseBodyDto, totalPayableCharge);
                                postJournalAndUpdateChargeTaxRecordInDB(loan, customerJournalDto, chargeAndTaxModel);

                                // if this charge is subject to tax, then calculate the tax amount and create a journal for each of the applicable tax.
                                chargeResponseBodyDto.getData().getCharge_applicable_taxes().stream()
                                        .forEach((applicableTax) -> {

                                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTax_id(), prependBearerToAccessToken(accessToken));
                                            double totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), totalPayableCharge);

                                            if (totalPayableTax > 0) {
                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                                        .creditAmount(totalPayableTax)
                                                        .creditNarration("Tax Payable for the charge:" + charge.getChargeName()
                                                                + " of total amount of " + taxResponseBodyDto.getData().getCurrency() + ". " + totalPayableCharge +
                                                                " on loan disbursement of " + taxResponseBodyDto.getData().getCurrency() + ". " + principalAmount)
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
                                                ChargeAndTaxModel taxModel = createChargeObjectAppendToCollections(loan, principalAmount, disbursementTrancheModel, customerJournal, charge, taxResponseBodyDto, totalPayableTax);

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
    public void applyUpfrontTaxDeductionsOnLoanDisbursed(final LoanModel loan, final ProductResponseDto productResponseDto,
                                                         CorporateDisbursementTranchesModel disbursementTrancheModel,
                                                         AccountEventEnum eventName, final String accessToken, Double principalAmt) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  Iterate through all applied tax, calculate the tax amount charged, create a journal and add to the customerJournalList
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), prependBearerToAccessToken(accessToken));
                            double totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), principalAmt);

                            // If totalPayableTax is > 0 then create a journal for the charge
                            if (totalPayableTax > 0) {
                                String currency = taxResponseBodyDto.getData().getCurrency();
                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                        .creditAmount(totalPayableTax)
                                        .creditNarration("Tax Payable:" + tax.getChargeName()
                                                + " on loan disbursement of " + currency + ". " + principalAmt)
                                        .creditAccountNumber(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code())
                                        .build();

                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                        .debitAmount(totalPayableTax)
                                        .debitNarration("Upfront tax charge for :" + tax.getChargeName()
                                                + " on loan disbursed of " + currency + ". " + principalAmt)
                                        .debitAccountNumber(loan.getDisburseAcct())
                                        .build();

                                // create a chargeAndTax object representing the transaction that will later be logged into the database
                                CustomerJournalDto customerJournalDto = createCustomerJournal(loan, currency, taxCreditEntry, taxDebitEntry);
                                ChargeAndTaxModel chargeAndTaxModel = createChargeObjectAppendToCollections(loan, principalAmt, disbursementTrancheModel, customerJournalDto, tax, taxResponseBodyDto.getData(), totalPayableTax);
                                postJournalAndUpdateChargeTaxRecordInDB(loan, customerJournalDto, chargeAndTaxModel);

                            }
                        });
            }
        }
    }

    private ChargeAndTaxModel createChargeObjectAppendToCollections(LoanModel loan, Double principalAmount,
                                                                             CorporateDisbursementTranchesModel disbursementTrancheModel,
                                                                             CustomerJournalDto customerJournalDto, ChargesTaxesPenaltyDto charge,
                                                                             Object chargeResponseBodyDto, Double totalPayableCharge) {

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
        chargeModel.setApprovedDate(LocalDateTime.now());
        if (chargeResponseBodyDto instanceof ChargeResponseBodyDto) {
            chargeModel.setDescription("Upfront " + charge.getChargeName()
                    + " on loan disbursement of " + charge.getCurrency() + ". " + principalAmount);
        } else if (chargeResponseBodyDto instanceof TaxResponseBodyDto) {
            chargeModel.setDescription("Tax charge for :" + ((TaxResponseBodyDto) chargeResponseBodyDto).getData().getName());
        }
        chargeModel.setInitiateChargeDeduction(true);
        chargeModel.setApprovedDate(LocalDateTime.now());
        chargeModel.setJournalPosted(false);
        chargeModel.setApprovedBy(loan.getReviewedBy());
        chargeModel.setApprovedById(loan.getReviewedById());
        chargeModel.setChargeTaxRequestJson(journalRequestJson);
        chargeModel.setLoanId(loan);
        chargeModel.setCreatedBy(SYSTEM_NAME);
        chargeModel.setCreatedById(loan.getReviewedById());
        chargeModel.setDateCreated(LocalDateTime.now());
        chargeModel.setDisbursementTranchId(disbursementTrancheModel);
        ChargeAndTaxModel chargeAndTaxModel = chargesAndTaxesRepository.save(chargeModel);

        return chargeAndTaxModel;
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
                        totalCharge += computedPercentageCharge > chargeAmount ? computedPercentageCharge : chargeAmount;
                    } else {
                        totalCharge += computedPercentageCharge > chargeAmount ? chargeAmount : computedPercentageCharge;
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
                    totalTax += computedPercentageCharge > Double.parseDouble(taxValue.getTax_amount()) ? computedPercentageCharge : Double.parseDouble(taxValue.getTax_amount());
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
    public LoanModel saveLoanDisbursementDetails(LoanModel loan, Optional<AccountingEntryDto> accountingEntry,
                                                 final String customerJournalRequest) {
        DisburseLoanDetailsModel disburseLoanDetailsModel = createDisburseLoanDetailsModelObject(loan,
                customerJournalRequest);

        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        loan.setDisbursementAccountLedgerId(accountingEntry.get().getDebitLedger().getId().toString());
        loan.setDisburseLoanDetailsCollection(disburseLoanDetailsModels);
        return corporateLoanRepository.save(loan);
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
            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            String journalTransactionId = null;

            if (journalResponseNode.get(isSuccessLabel).asBoolean()) {
                journalTransactionId = journalResponseNode.get("value").get("transactionId").asText();
                log.info("Journal posted successfully: Success code: {} Response Message Body: {}", customerJournalDtoResponse.getStatusCode(), customerJournalDtoResponse.getBody());
            } else {
                errors = journalResponseNode.get("ErrorMessage").asText();
                log.error("An error occurred while trying to post journal transaction: Exception details: {}", errors);
                //initiateJournalTransactionsReversal();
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
                    chargeAndTaxModel.setCreatedById(loanModel.getReviewedById());
                    chargeAndTaxModel.setLastModifiedDate(LocalDateTime.now());
                    chargesAndTaxesRepository.save(chargeAndTaxModel);
                } else if (corporateLoanDisbursementDetailRepository.findById(transaction.getKey()).isPresent()) {
                    DisburseLoanDetailsModel disburseLoanDetailsModel = corporateLoanDisbursementDetailRepository.findById(transaction.getKey()).get();
                    disburseLoanDetailsModel.setTransactionReversed(true);
                    disburseLoanDetailsModel.setTransactionReversalBody(responseStatus.getJournal_response_body());
                    disburseLoanDetailsModel.setLastModifiedBy(SYSTEM_NAME);
                    disburseLoanDetailsModel.setLastModifiedDate(LocalDateTime.now());
                    corporateLoanDisbursementDetailRepository.save(disburseLoanDetailsModel);
                } else if (corporateEquityContributionRepository.findById(transaction.getKey()).isPresent()) {
                    EquityContributionModel equityContributionModel = corporateEquityContributionRepository.findById(transaction.getKey()).get();
                    equityContributionModel.setTransactionReversalBody(responseStatus.getJournal_response_body());
                    equityContributionModel.setTransactionReversed(true);
                    equityContributionModel.setLastModifiedBy(SYSTEM_NAME);
                    equityContributionModel.setLastModifiedDate(LocalDateTime.now());
                    corporateEquityContributionRepository.save(equityContributionModel);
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
        double principleAmount = getNewPrincipleAfterEquityDeduction(loan);

        // deducting the equity contribution from the principal amount before disbursement
        if(loan.getEquityContribution() != null && loan.getEquityContribution().intValue() > 0){
            principleAmount = loan.getPrincipal().doubleValue() - ((loan.getEquityContribution().doubleValue() / 100.00) * loan.getPrincipal().doubleValue());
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
                .creditNarration("Tranches Disbursement | Tranch Amount: " + loan.getCurrency() + ". " + tranchPrincipalAmt)
                .build();

        // We are debiting the bank's account
        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAmount(tranchPrincipalAmt)
                .debitAccountNumber(debitAccountNumber)
                .debitNarration("Tranches Disbursement | Tranch Amount:" + loan.getCurrency() + ". " + tranchPrincipalAmt + " to customer:" + (isDisbursementToOtherCustomerAccount(loan) ? loan.getDisbursementAccountSource().name() : loan.getCustomerName()) + " accountNumber: " + recipientAccountNumber)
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

    public double getNewPrincipleAfterEquityDeduction(LoanModel loan) {
        double principleAmount = loan.getPrincipal().doubleValue();
        if (loan.getEquityContribution() != null && loan.getEquityContribution().intValue() > 0) {
            principleAmount = loan.getPrincipal().doubleValue() - ((loan.getEquityContribution().doubleValue() / 100.00) * loan.getPrincipal().doubleValue());
        }
        return principleAmount;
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
            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            String errors = null;
            String journalTransactionId = null;

            if (journalResponseNode.get(isSuccessLabel).asBoolean()) {
                journalTransactionId = journalResponseNode.get("value").get("transactionId").asText();
                log.info("Journal transaction reversal request for transactionId: {} was successful: Success code: {} Response Message Body: {}", journalTransactionReversalDto.getTransactionId(), journalReversalResponse.getStatusCode(), journalReversalResponse.getBody());
            } else {
                errors = journalResponseNode.get("ErrorMessage").asText();
            }
            journalResponseStatus = JournalResponseStatus.builder()
                    .transactionId(journalTransactionId)
                    .is_posting_success(journalResponseNode.get(isSuccessLabel).asBoolean())
                    .journal_response_body(getConvertedString(journalResponseNode))
                    .error_message(errors)
                    .build();

        } catch (Exception exception) {
            log.error("An error occurred while trying initiate journal transaction reversal for transactionId: {} Exception Details {}", journalTransactionReversalDto.getTransactionId(), journalResponseStatus.getError_message());
            throw new InternalErrorException("An error occurred while trying initiate journal transaction reversal for transactionId: " + journalTransactionReversalDto.getTransactionId() + " Exception Details" + journalResponseStatus.getError_message());
        }
        return journalResponseStatus;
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

    public CorporateDisbursementTranchesModel createTranchDisburseLoanModelObject(final LoanModel loan,
                                                                                  final String customerJournalRequest) {
        CorporateDisbursementTranchesModel disbursementTranch = new CorporateDisbursementTranchesModel();
        disbursementTranch.setLoanId(loan);
        disbursementTranch.setCreatedBy(loan.getCreatedBy());
        disbursementTranch.setCreatedById(loan.getCreatedById());
        disbursementTranch.setDateCreated(LocalDateTime.now());
        disbursementTranch.setDisbursed(false);
        disbursementTranch.setJournal_request_body(customerJournalRequest);
        disbursementTranch.setJournal_response_body(null);

        return disbursementTranch;
    }

    public String prependBearerToAccessToken(String accessToken) {
        return "Bearer " + accessToken;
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
