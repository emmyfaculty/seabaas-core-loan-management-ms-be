package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.constants.Constants.TRANSACTION_SOURCE;
import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.journal.CustomerJournalCreatorClient;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ChargesTaxesPenaltyDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.response.ChargeResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ProductChargeAndTaxResponseBodyDto;
import com.bazaratech.seabaas.dto.response.TaxResponseBodyDto;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.bazaratech.seabaas.model.ChargeAndTaxModel;
import com.bazaratech.seabaas.model.DisburseLoanDetailsModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.ChargesAndTaxesRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.IntStream;

@Service
@Slf4j
public class LoanDisbursementService {

    private final LoanRepository loanRepository;
    private final RetrieveProductDetails productDetails;
    private final CustomerJournalCreatorClient customerJournalCreatorClient;
    private final ObjectMapper objectMapper;
    private final ChargeDetailRetriever chargeDetailsRetriever;
    private final TaxDetailRetriever taxDetailRetriever;
    private final ChargesAndTaxesRepository chargesAndTaxesRepository;

    List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
    List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();
    Set<ChargeAndTaxModel> chargeAndTaxModels = new HashSet<>();

    @Autowired
    public LoanDisbursementService(final LoanRepository loanRepository, final RetrieveProductDetails productDetails, final ChargeDetailRetriever chargeDetailsRetriever,
                                   final CustomerJournalCreatorClient customerJournalCreatorClient, final ObjectMapper objectMapper,
                                   final TaxDetailRetriever taxDetailRetriever, final ChargesAndTaxesRepository chargesAndTaxesRepository) {
        this.loanRepository = loanRepository;
        this.productDetails = productDetails;
        this.objectMapper = objectMapper;
        this.chargeDetailsRetriever = chargeDetailsRetriever;
        this.taxDetailRetriever = taxDetailRetriever;
        this.customerJournalCreatorClient = customerJournalCreatorClient;
        this.chargesAndTaxesRepository = chargesAndTaxesRepository;
    }

    /**
     * Invokes /postJournal API provided by peerless team to disburse the loan into provided customer
     * primary account number
     *
     * @param loan        - the Loan Object
     * @param accessToken - accessToken
     * @return
     */
    @Transactional
    public String disburseLoanToCustomer(final LoanModel loan, final String accessToken) {

        log.info("disburseLoanToCustomer invoked. ");
        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntry(),
                AccountEventEnum.Disbursement);

        if (accountingEntry.isEmpty()) {
            throw new BadRequestException("Account Event 'Disbursement' is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        } else if (accountingEntry.get().getDebitLedger() == null || accountingEntry.get().getDebitLedger().getGl() == null) {
            throw new BadRequestException("Debit Ledger or Debit AccountNumber is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        }

        CustomerJournalDto customerJournalRequestDto = createCustomerJournalDtoObject(loan, accountingEntry.get().getDebitLedger().getAccountNumber());
        String customerJournalRequestString = getCustomerJournalString(customerJournalRequestDto);
        String customerJournalResponse = postJournalEntry(customerJournalRequestDto);
        // save disbursed loan transaction in Database
        saveLoanDisbursementDetails(loan, accountingEntry, customerJournalRequestString, customerJournalResponse);

        // calculate and apply upfront charge deductions on loan
        applyUpfrontChargeDeductionsOnLoanDisbursed(loan, productResponseDto, accessToken);
        // calculate and apply upfront tax deductions on loan
        applyUpfrontTaxDeductionsOnLoanDisbursed(loan, productResponseDto, accessToken);
        return customerJournalResponse;
    }

    @Transactional
    public void applyUpfrontChargeDeductionsOnLoanDisbursed(final LoanModel loan, final ProductResponseDto productResponseDto, final String accessToken) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //step 1 // TODO: Fetch the product & extract charges arrays
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges))
                        .forEach((charge) -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getChargeAndTaxId(), accessToken);
                            Double totalPayableCharge = calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getCharge_value(), loan.getPrincipal().doubleValue());
                            // create credit entry - that will later be posted to the journal
                            CustomerJournalDto.CreditEntries chargeCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                    .creditAmount(totalPayableCharge)
                                    .creditNarration("Upfront charges for :" + charge.getChargeName()
                                            + "on loan disbursement of " + charge.getCurrency() + ". " + loan.getPrincipal())
                                    .creditAccountNumber(chargeResponseBodyDto.getCharge_impacted_ledgers().get(0).getLedger_code())
                                    .build();
                            creditEntries.add(chargeCreditEntry);

                            // create debit entry - that will later be posted to the journal
                            CustomerJournalDto.DebitEntries chargeDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                    .debitAmount(totalPayableCharge)
                                    .debitNarration("Upfront charge deduction for :" + charge.getChargeName()
                                            + "on loan disbursed of " + charge.getCurrency() + ". " + loan.getPrincipal())
                                    .debitAccountNumber(loan.getDisburseAcct())
                                    .build();
                            debitEntries.add(chargeDebitEntry);
                            createChargeObjectAppendToCollections(loan, charge, chargeResponseBodyDto, totalPayableCharge);

                            chargeResponseBodyDto.getCharge_applicable_taxes().stream()
                                    .forEach((applicableTax) -> {
                                        TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTax_id(), accessToken);
                                        Double totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getTax_values(), loan.getPrincipal().doubleValue());

                                        CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                                .creditAmount(totalPayableTax)
                                                .creditNarration("Tax Payable for charge:" + charge.getChargeName()
                                                        + "on loan disbursement of " + charge.getCurrency() + ". " + loan.getPrincipal())
                                                .creditAccountNumber(taxResponseBodyDto.getTax_impacted_ledgers().get(0).getLedger_code())
                                                .build();
                                        creditEntries.add(taxCreditEntry);

                                        CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                                .debitAmount(totalPayableCharge)
                                                .debitNarration("Upfront tax charges for :" + charge.getChargeName()
                                                        + "on loan disbursed of " + charge.getCurrency() + ". " + loan.getPrincipal())
                                                .debitAccountNumber(loan.getDisburseAcct())
                                                .build();
                                        debitEntries.add(taxDebitEntry);

                                        // create a charge model object for insertion into the DB.
                                        ChargeAndTaxModel taxModel = new ChargeAndTaxModel();
                                        taxModel.setChargeType(charge.getChargeType().name());
                                        taxModel.setChargeAmountType(charge.getChargeType().name());
                                        taxModel.setCharge(totalPayableCharge);
                                        taxModel.setPercentCharge(charge.getCurrency());
                                        taxModel.setLedger(chargeResponseBodyDto.getCharge_impacted_ledgers().get(0).getLedger_code());
                                        taxModel.setApprovedDate(LocalDateTime.now());
                                        taxModel.setDescription("Tax charges for :" + charge.getChargeName()
                                                + "on loan disbursement of " + charge.getCurrency() + ". " + loan.getPrincipal());
                                        taxModel.setInitiateChargeDeduction(true);
                                        taxModel.setApprovedDate(LocalDateTime.now());
                                        taxModel.setJournalPosted(false);
                                        chargeAndTaxModels.add(taxModel);
                                    });
                        });

                // Todo: Once loop ends -> Create a bulk journaldto(add credits and debits) and call the API endpoint.

                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                        .requestId(UUID.randomUUID().toString())
                        .initiatedBy(loan.getApprover())
                        .approvedBy(loan.getApprover())
                        .transactionCategory(TRANSACTION_CATEGORY) // 0 - means it's bank induced transaction
                        .transactionSource(TRANSACTION_SOURCE)
                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                        .initiatedByBranchCode(loan.getApproverBranch())
                        .approvedByBranchCode(loan.getApproverBranch()) // need to change this
                        .thirdPartySource(SYSTEM_NAME)
                        .currencyCode(loan.getCurrency())
                        .approvedDate(loan.getApprovedDate().toLocalDateTime().toString())
                        .initiatedDate(loan.getApprovedDate().toLocalDateTime().toString())
                        .valueDate(LocalDateTime.now().toString())
                        .creditEntries(creditEntries)
                        .debitEntries(debitEntries)
                        .build();

                String customerJournalResponse = postJournalEntry(customerJournalDto);
                saveChargesAndTaxesAfterPostingJournal(loan, chargeAndTaxModels, getCustomerJournalString(customerJournalDto), customerJournalResponse);
            }
        }
    }

    @Transactional
    public void applyUpfrontTaxDeductionsOnLoanDisbursed(final LoanModel loan, final ProductResponseDto productResponseDto, final String accessToken) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  Filter taxes
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes))
                        .forEach((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getChargeAndTaxId(), accessToken);
                            Double totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getTax_values(), loan.getPrincipal().doubleValue());

                            CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                    .creditAmount(totalPayableTax)
                                    .creditNarration("Tax Payable for charge:" + tax.getChargeName()
                                            + "on loan disbursement of " + tax.getCurrency() + ". " + loan.getPrincipal())
                                    .creditAccountNumber(taxResponseBodyDto.getTax_impacted_ledgers().get(0).getLedger_code())
                                    .build();
                            creditEntries.add(taxCreditEntry);

                            CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                    .debitAmount(totalPayableTax)
                                    .debitNarration("Upfront tax charges for :" + tax.getChargeName()
                                            + "on loan disbursed of " + tax.getCurrency() + ". " + loan.getPrincipal())
                                    .debitAccountNumber(loan.getDisburseAcct())
                                    .build();
                            debitEntries.add(taxDebitEntry);

                            // create a charge model object for insertion into the DB.
                            ChargeAndTaxModel taxModel = new ChargeAndTaxModel();
                            taxModel.setChargeType(tax.getChargeType().name());
                            taxModel.setChargeAmountType(tax.getChargeType().name());
                            taxModel.setCharge(totalPayableTax);
                            taxModel.setPercentCharge(tax.getCurrency());
                            taxModel.setLedger(taxResponseBodyDto.getTax_impacted_ledgers().get(0).getLedger_code());
                            taxModel.setApprovedDate(LocalDateTime.now());
                            taxModel.setDescription("Tax charges for :" + tax.getChargeName()
                                    + "on loan disbursement of " + tax.getCurrency() + ". " + loan.getPrincipal());
                            taxModel.setInitiateChargeDeduction(true);
                            taxModel.setApprovedDate(LocalDateTime.now());
                            taxModel.setJournalPosted(false);
                            chargeAndTaxModels.add(taxModel);
                        });

                // Todo: Once loop ends -> Create a bulk journaldto(add credits and debits) and call the API endpoint.

                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                        .requestId(UUID.randomUUID().toString())
                        .initiatedBy(loan.getApprover())
                        .approvedBy(loan.getApprover())
                        .transactionCategory(TRANSACTION_CATEGORY) // 0 - means it's bank induced transaction
                        .transactionSource(TRANSACTION_SOURCE)
                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                        .initiatedByBranchCode(loan.getApproverBranch())
                        .approvedByBranchCode(loan.getApproverBranch()) // need to change this
                        .thirdPartySource(SYSTEM_NAME)
                        .currencyCode(loan.getCurrency())
                        .approvedDate(loan.getApprovedDate().toLocalDateTime().toString())
                        .initiatedDate(loan.getApprovedDate().toLocalDateTime().toString())
                        .valueDate(LocalDateTime.now().toString())
                        .creditEntries(creditEntries)
                        .debitEntries(debitEntries)
                        .build();

                String customerJournalResponse = postJournalEntry(customerJournalDto);
                saveChargesAndTaxesAfterPostingJournal(loan, chargeAndTaxModels, getCustomerJournalString(customerJournalDto), customerJournalResponse);
            }
        }
    }

    private void createChargeObjectAppendToCollections(LoanModel loan, ChargesTaxesPenaltyDto charge, ChargeResponseBodyDto chargeResponseBodyDto, Double totalPayableCharge) {

        // create a chargeAndTax object representing the transaction that will later be saved in database
        ChargeAndTaxModel chargeModel = new ChargeAndTaxModel();
        chargeModel.setChargeType(charge.getChargeType().name());
        chargeModel.setChargeAmountType(charge.getChargeType().name());
        chargeModel.setCharge(totalPayableCharge);
        chargeModel.setPercentCharge(charge.getCurrency());
        chargeModel.setLedger(chargeResponseBodyDto.getCharge_impacted_ledgers().get(0).getLedger_code());
        chargeModel.setApprovedDate(LocalDateTime.now());
        chargeModel.setDescription("Upfront charges for :" + charge.getChargeName()
                        + "on loan disbursement of " + charge.getCurrency() + ". " + loan.getPrincipal());
        chargeModel.setInitiateChargeDeduction(true);
        chargeModel.setApprovedDate(LocalDateTime.now());
        chargeModel.setJournalPosted(false);

        chargeAndTaxModels.add(chargeModel);
    }

    @Transactional
    private void saveChargesAndTaxesAfterPostingJournal(LoanModel loan, Collection<ChargeAndTaxModel> chargeAndTaxModels,
                                                        final String customerJournalRequest, final String customerJournalResponse) {

        JsonNode journalResponseNode = null;
        boolean isDisbursementSuccess;
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            journalResponseNode = objectMapper.readTree(customerJournalResponse);
            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            isDisbursementSuccess = journalResponseNode.get(isSuccessLabel).asBoolean();
        } catch (Exception exception) {
            throw new UnProcessableEntityException("An error occurred while " +
                    "reading journal response . Exception details: " + exception.getMessage());
        }

        chargeAndTaxModels.stream()
                .forEach((chargeAndTaxModel) -> {
                    chargeAndTaxModel.setJournalPosted(isDisbursementSuccess);
                    chargeAndTaxModel.setChargeTaxRequestJson(customerJournalRequest);
                    chargeAndTaxModel.setChargeTaxResponseJson(customerJournalResponse);
                    chargeAndTaxModel.setJournalPosted(isDisbursementSuccess);
                    chargeAndTaxModel.setLoanId(loan);
                    chargesAndTaxesRepository.save(chargeAndTaxModel);
                });
    }

    public Double calculateTotalPayableChargesOnLoan(Collection<ChargeResponseBodyDto.ChargeValue> chargeValues, Double principleAmount) {
        log.info("calculateTotalPayableChargesOnLoan() invoked");

        Double totalCharge = 0.0000;

        for (ChargeResponseBodyDto.ChargeValue chargeValue : chargeValues) {
            ChargeType chargeType = chargeValue.getCharge_type();
            ApplicableAmountType applicableAmountType = chargeValue.getApplicableAmountType();
            switch (chargeType) {
                case FIXED_CHARGE -> {
                    if (applicableAmountType.equals(ApplicableAmountType.Percent)) {
                        Double percentageValue = Double.valueOf(chargeValue.getCharge_amount()) / 100;

                        if (chargeValue.isCharge_interval()) {
                            Double perIntervalChargeAmount = Double.valueOf(chargeValue.getCharge_amount());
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
                            Double perIntervalChargeAmount = Double.valueOf(chargeValue.getCharge_amount());
                            int totalIntervals = (int) (principleAmount / perIntervalChargeAmount);
                            totalCharge += totalIntervals * perIntervalChargeAmount;
                        } else {
                            totalCharge += Double.valueOf(chargeValue.getCharge_amount());
                        }
                    }
                }
                case VARIABLE_CHARGE -> {
                    if (principleAmount <= Double.valueOf(chargeValue.getMinimum_transaction_value())) {
                        continue;
                    }

                    Double perIntervalChargeAmount = Double.valueOf(chargeValue.getCharge_amount());
                    Double maximum_transaction_value = Double.valueOf(chargeValue.getMaximum_transaction_value());
                    Double minimum_transaction_value = Double.valueOf(chargeValue.getMinimum_transaction_value());
                    if (applicableAmountType.equals(ApplicableAmountType.Percent)) {
                        Double percentageValue = Double.valueOf(chargeValue.getCharge_amount()) / 100;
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
                            totalCharge += totalIntervals * perIntervalChargeAmount;
                        } else {
                            totalCharge += Double.valueOf(chargeValue.getCharge_amount());
                        }
                    }
                }
                case COMPARABLE_CHARGE -> {
                    Double percentageValue = Double.valueOf(chargeValue.getCompare_charge_percentage_value()) / 100;
                    Double computedPercentageCharge = (percentageValue * principleAmount);
                    totalCharge += computedPercentageCharge > Double.valueOf(chargeValue.getCharge_amount()) ? computedPercentageCharge : Double.valueOf(chargeValue.getCharge_amount());
                }
            }
        }
        return totalCharge;
    }

    public Double calculateTotalPayableTaxChargeOnLoan(Collection<TaxResponseBodyDto.TaxValue> applicableTaxValues, Double principleAmount) {
        log.info("calculateTotalPayableTaxChargeOnLoan() invoked");

        Double totalTax = 0.0000;

        for (TaxResponseBodyDto.TaxValue taxValue : applicableTaxValues) {
            TaxType taxType = taxValue.getTax_type();
            ApplicableAmountType applicableAmountType = taxValue.getApplicableAmountType();
            switch (taxType) {
                case FIXED_TAX -> {
                    if (applicableAmountType.equals(ApplicableAmountType.Percent)) {
                        Double percentageValue = Double.valueOf(taxValue.getTax_amount()) / 100;

                        if (taxValue.isTax_interval()) {
                            Double perIntervalTaxAmount = Double.valueOf(taxValue.getTax_amount());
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
                            Double perIntervalTaxAmount = Double.valueOf(taxValue.getTax_amount());
                            int totalIntervals = (int) (principleAmount / perIntervalTaxAmount);
                            totalTax += totalIntervals * perIntervalTaxAmount;
                        } else {
                            totalTax += Double.valueOf(taxValue.getTax_amount());
                        }
                    }
                }
                case VARIABLE_TAX -> {
                    if (principleAmount <= Double.valueOf(taxValue.getMinimum_transaction_value())) {
                        continue;
                    }

                    Double perIntervalTaxAmount = Double.valueOf(taxValue.getTax_amount());
                    Double maximum_transaction_value = Double.valueOf(taxValue.getMaximum_transaction_value());
                    Double minimum_transaction_value = Double.valueOf(taxValue.getMinimum_transaction_value());
                    if (applicableAmountType.equals(ApplicableAmountType.Percent)) {
                        Double percentageValue = Double.valueOf(taxValue.getTax_amount()) / 100;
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
                            totalTax += Double.valueOf(taxValue.getTax_amount());
                        }
                    }
                }
                case COMPARE_TAX -> {
                    Double percentageValue = Double.valueOf(taxValue.getCompare_tax_percentage_value()) / 100;
                    Double computedPercentageCharge = (percentageValue * principleAmount);
                    totalTax += computedPercentageCharge > Double.valueOf(taxValue.getTax_amount()) ? computedPercentageCharge : Double.valueOf(taxValue.getTax_amount());
                }
            }
        }
        return totalTax;
    }

    @Transactional
    private void saveLoanDisbursementDetails(LoanModel loan, Optional<AccountingEntryDto> accountingEntry,
                                             final String customerJournalRequest, final String customerJournalResponse) {
        DisburseLoanDetailsModel disburseLoanDetailsModel = createDisburseLoanDetailsModelObject(loan,
                customerJournalRequest, customerJournalResponse);

        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        loan.setApplicationStage(LoanActivityState.PERFORMING);
        loan.setDisburseDate(getCurrentTimestamp());
        loan.setDisbursementAccountLedgerId(accountingEntry.get().getDebitLedger().getId().toString());
        loan.setLastModifiedDate(getCurrentTimestamp());
        loan.setDisburseLoanDetailsCollection(disburseLoanDetailsModels);
        loan.setLoanRecord(true);
        loan.setLoanRequest(false);
        loan.setStatus(LoanStatus.DISBURSED);
        loanRepository.save(loan);
    }

    /**
     * Creates a journal entry on /postJournal API endpoint
     *
     * @param customerJournalDto - the journal object to be sent as payload
     */
    public String postJournalEntry(CustomerJournalDto customerJournalDto) {

        ResponseEntity<String> customerJournalDtoResponse =
                customerJournalCreatorClient.createCustomerJournalEntry(customerJournalDto);

        JsonNode journalResponseNode = null;
        journalResponseNode = getJsonNode(customerJournalDtoResponse);

        String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";

        if (!journalResponseNode.get(isSuccessLabel).asBoolean()) {
            log.error("An error occurred while trying to post the journal. Exception Details:" + journalResponseNode.get("ErrorMessage").asText());
            throw new InternalErrorException("An error occurred while trying to post the journal. Exception Details:" +
                    journalResponseNode.get("ErrorMessage").asText());
        }

        String journalResponseJsonString = "";
        journalResponseJsonString = getConvertedString(journalResponseNode);
        return journalResponseJsonString;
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

    private String getCustomerJournalString(CustomerJournalDto customerJournal) {
        String customerJournalRequestString = "";
        try {
            customerJournalRequestString = objectMapper.writeValueAsString(customerJournal);
        } catch (JsonProcessingException exception) {
            log.error("Exception occurred while converting customerJournalDto Object to a json string" + exception.getMessage());
        }
        return customerJournalRequestString;
    }

    /**
     * creates journal request object required while posting the journal to /postJournal API
     *
     * @param loan - the Loan Object
     * @return @{@link CustomerJournalDto}
     */
    public CustomerJournalDto createCustomerJournalDtoObject(final LoanModel loan, final String debitAccountNumber) {

        // We are crediting the customer's bank account
        CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                .creditAmount(loan.getPrincipal().doubleValue())
                .creditAccountNumber(loan.getDisburseAcct())
                .creditNarration("Receiving loan amount of " + loan.getCurrency() + ". " + loan.getPrincipal().doubleValue() + "" +
                        "for loan applied")
                .build();

        // We are debiting the bank's account
        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAmount(loan.getPrincipal().doubleValue())
                .debitAccountNumber(debitAccountNumber)
                .debitNarration("Loan disbursement of amount " + loan.getCurrency() + ". " + loan.getPrincipal().doubleValue() + " to customer " +
                        "-Name:" + loan.getCustomerName() + " accountNumber:" + loan.getDisburseAcct())
                .build();

        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(loan.getApprover())
                .approvedBy(loan.getApprover())
                .transactionCategory(TRANSACTION_CATEGORY)
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(TRANSACTION_SUBSOURCE)
                .initiatedByBranchCode(loan.getApproverBranch())
                .approvedByBranchCode(loan.getApproverBranch()) // need to change this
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
                                                                         final String customerJournalRequest, final String customerJournalResponse) {

        JsonNode journalResponseNode = null;
        boolean isDisbursementSuccess;
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            journalResponseNode = objectMapper.readTree(customerJournalResponse);
            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            isDisbursementSuccess = journalResponseNode.get(isSuccessLabel).asBoolean();
        } catch (Exception exception) {
            throw new UnProcessableEntityException("An error occurred while " +
                    "reading journal response . Exception details: " + exception.getMessage());
        }

        DisburseLoanDetailsModel disburseLoanDetailsModel = new DisburseLoanDetailsModel();
        disburseLoanDetailsModel.setLoanId(loan);
        disburseLoanDetailsModel.setApprovedBy(loan.getApprover());
        disburseLoanDetailsModel.setDisbursementMethod(loan.getDisburseMethod().name());
        disburseLoanDetailsModel.setApprovedById(loan.getApprovedById());
        disburseLoanDetailsModel.setCreatedBy(loan.getCreatedBy());
        disburseLoanDetailsModel.setCreatedById(loan.getCreatedById());
        disburseLoanDetailsModel.setDateCreated(LocalDateTime.now());
        disburseLoanDetailsModel.setApprovedDate(loan.getApprovedDate().toLocalDateTime() != null ? loan.getApprovedDate().toLocalDateTime() : null);
        disburseLoanDetailsModel.setTenantId(loan.getTenantId());
        disburseLoanDetailsModel.setDisbursementSuccess(isDisbursementSuccess);
        disburseLoanDetailsModel.setJournal_request_body(customerJournalRequest);
        disburseLoanDetailsModel.setJournal_response_body(customerJournalResponse);
        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        return disburseLoanDetailsModel;
    }
}
