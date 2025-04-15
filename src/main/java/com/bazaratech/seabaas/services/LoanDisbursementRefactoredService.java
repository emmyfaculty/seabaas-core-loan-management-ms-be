package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.journal.JournalTransactionReversalClient;
import com.bazaratech.seabaas.client.journal.TransactionJournalCreatorClient;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.transactions.AccountTransactionsRetriever;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.request.ChargeApplicableTaxDto;
import com.bazaratech.seabaas.dto.request.ImpactedLedgerDto;
import com.bazaratech.seabaas.dto.request.JournalTransactionReversalDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.bazaratech.seabaas.model.lms.*;
import com.bazaratech.seabaas.repository.lms.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.apache.commons.lang3.StringUtils;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.bazaratech.seabaas.util.CommonUtil.*;
import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.Constants.LARGEST_OF_COMPARE_PARAMETER;
import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

@Service
//@Slf4j
@RequiredArgsConstructor
public class LoanDisbursementRefactoredService {

    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRestructuringRepository loanRestructuringRepository;
    private final LoanTranchRepository loanTranchRepository;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final TransactionJournalCreatorClient transactionJournalCreatorClient;
    private final ObjectMapper objectMapper;
    private final ChargeDetailRetriever chargeDetailsRetriever;
    private final TaxDetailRetriever taxDetailRetriever;
    private final ChargesAndTaxesRepository chargesAndTaxesRepository;
    private final EquityContributionRepository equityContributionRepository;
    private final JournalTransactionReversalClient journalTransactionReversalClient;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final EmailNotificationService emailNotificationService;
    private final InAppNotificationService inAppNotificationService;
    private final ChargeService chargeService;
    private final ChargeModelRepository chargeModelRepository;
    private final AccountRetrieverClient accountRetrieverClient;
    private final LoanAssetRepository loanAssetRepository;
    private final AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo;
    private final AccountTransactionsRetriever accountTransactionsRetriever;
    private final ModelMapper modelMapper;
    private final CommonUtil commonUtil;
    private final ConsumedPortfolioRepo consumedPortfolioRepo;
    private final JournalPostingRepository journalPostingRepository;
    @Autowired
    private LoggerUtil log;


    public void disburseLoanToCustomer(LoanRequestModel loanRequest, Collection<LoanTranchModel> tranches, Map<String, String> loanMap,
                                        AuditMetaInfoDto auditMetaInfoDto) {
        DisbursementData disbursementData = null;
        try {
            if (handleSpecialLoanCases(loanRequest, tranches, loanMap, auditMetaInfoDto)) {
                return;
            }
            // Validate portfolio limit
            validatePortfolioLimit(loanRequest);

            disbursementData = prepareDisbursementData(loanRequest, tranches, auditMetaInfoDto);

            // Process the disbursement with the new order (charges first, then principal)
            processDisbursementWithJournalPosting(loanRequest, tranches, loanMap, auditMetaInfoDto, disbursementData);
        } catch (Exception e) {
            assert disbursementData != null;
            handleDisbursementException(e, loanRequest, disbursementData.getSuccessfulJournalTransactionIds());
        }

    }

    private boolean isDisbursementToOtherCustomerAccount(LoanRequestModel loanRequestModel) {
        return (loanRequestModel.getOtherAcctNo() != null && (!loanRequestModel.getDisburseAcct().equals(loanRequestModel.getOtherAcctNo()) || !loanRequestModel.getRepaymentAcct().equals(loanRequestModel.getOtherAcctNo())) &&
                loanRequestModel.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.ACCOUNT_INFORMATION_OF_ANY_OTHER_CUSTOMER));
    }

    /**
     * Creates a loan detail DTO from the loan request
     */
    private LoanDetailDto createLoanDetailDto(LoanRequestModel loanRequest) {
        return LoanDetailDto.builder()
                .loanContractAccount(loanRequest.getLoanAccount())
                .createdBy(loanRequest.getCreatedBy())
                .createdById(loanRequest.getCreatedById())
                .disbursementAcct(loanRequest.getDisburseAcct())
                .loanProductName(loanRequest.getProductName())
                .isDisbursementToOtherAccount(isDisbursementToOtherCustomerAccount(loanRequest))
                .otherCustomerAccount(loanRequest.getOtherAcctNo())
                .isRequest(true)
                .isApplyDefaultProductFees(loanRequest.isApplyDefaultProductFees())
                .primaryAccount(loanRequest.getAcctNo())
                .loanAccount(loanRequest.getLoanAccount())
                .isTranchEnabled(loanRequest.isTranchedDisbursementEnabled())
                .initiatorBranch(loanRequest.getInitiatorBranch())
                .reviewedBy(loanRequest.getReviewedBy())
                .reviewerBranch(loanRequest.getReviewerBranch())
                .id(loanRequest.getRequestId())
                .build();
    }

    @SneakyThrows
    private boolean isEquityContributionFunded(LoanRequestModel loanRequest) {
        try {
            String accessToken = CommonUtil.getCurrentUserToken();
            ResponseEntity<AccountRetrieverResponseDto> accountdetails;
            //String disbursementAccount = loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.CUSTOMER_REPAYMENT_ACCOUNT) ? loanRequest.getDisburseAcct() : loanRequest.getAcctNo();
            String disbursementAccount = loanRequest.getAcctNo();

            accountdetails = accountRetrieverClient.fetchAccountDetails(disbursementAccount, CommonUtil.prependBearerToAccessToken(accessToken));

            BigDecimal equityAmount = BigDecimal.valueOf(loanRequest.getEquityContribution().doubleValue()).setScale(DECIMAL_RESOLUTION, RoundingMode.HALF_UP);//loanRequest.getPrincipal().multiply(new BigDecimal(loanRequest.getEquityContribution()).divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP));

            if (accountdetails.getBody() == null || accountdetails.getBody().getValue() == null ||
                    accountdetails.getBody().getValue().getAvailableBalance() == null) {
                throw new UnProcessableEntityException("Exception occurred while processing the account balance. Account response is missing account balance attribute");
            }
            //validate if account has sufficient funds
            if (accountdetails.getBody().getValue().getAvailableBalance().compareTo(equityAmount) < 0) {
                String msg = String.format("Insufficient balance. Equity contribution amount of %s. %s must be available in the customer primary account: %s to complete this transaction", loanRequest.getCurrency(), equityAmount, loanRequest.getAcctNo());
                log.info("LoanDisbursementService | validateEquityContributionAmount | MSG: {}", msg);
                throw new NotFoundException(msg);
            }
            return true;
        } catch (Exception e) {
            log.error("LoanDisbursementService | validateEquityContributionAmount | Exception: {}", e.getLocalizedMessage());
            throw new InternalErrorException("An error occurred while validating if equityContribution is funded. "+e.getLocalizedMessage());
        }
    }


    /**
     * Checks if a tranche is eligible for disbursement
     */
    private boolean isEligibleForDisbursement(LoanTranchModel tranchRequest, LoanRequestModel loanRequest) {
        // Check if tranche is approved and pending disbursement
        boolean isStatusEligible = (loanRequest.getStatus().equals(LoanStatus.APPROVED)
                || loanRequest.getStatus().equals(LoanStatus.DISBURSED)
                || LoanStatus.APPROVED.equals(tranchRequest.getTranchStatus()))
                && DisbursementStatusEnum.PENDING.equals(tranchRequest.getDisbursementStatus());

        // Check if tranche is due for disbursement based on method and date
        boolean isDisbursementDue = (loanRequest.getDisburseMethod().equals(DisbursementMethodEnum.ON_APPROVAL)
                && tranchRequest.getTranchId() == 1)
                || ((tranchRequest.getScheduledDisbursementDate() != null
                && LocalDate.now().isAfter(tranchRequest.getScheduledDisbursementDate().toLocalDate()))
                || (tranchRequest.getScheduledDisbursementDate() != null
                && tranchRequest.getScheduledDisbursementDate().toLocalDate().isEqual(LocalDate.now())))
                || (LoanStatus.APPROVED.equals(tranchRequest.getTranchStatus()));

        return isStatusEligible && isDisbursementDue;
    }

    public List<ChargeResponseDto> formulateChargeResponseDto(ProductResponseDto productResponseDto, AccountEventEnum eventName) {
        List<ChargeResponseDto> listOfChargesAndTaxes = new ArrayList<>();
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach(charge -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), prependBearerToAccessToken(CommonUtil.getCurrentUserToken()));

                            List<ChargeValue> chargeValues = new ArrayList<>();
                            List<ChargeApplicableTaxDto> taxes = new ArrayList<>();
                            List<ImpactedLedgerDto> impactedLedgers = new ArrayList<>();

                            if (chargeResponseBodyDto.getData().getCharge_value() != null) {
                                chargeResponseBodyDto.getData().getCharge_value()
                                        .forEach(chargeValue -> {
                                            ChargeValue chargeValueDto = new ChargeValue();
                                            chargeValueDto.setCharge_amount(chargeValue.getCharge_amount());
                                            chargeValueDto.setCharge_interval(chargeValue.isCharge_interval());
                                            chargeValueDto.setCharge_amount_type(chargeValue.getCharge_amount_type());
                                            chargeValueDto.setCharge_type(chargeValue.getCharge_type());
                                            chargeValueDto.setCharge_interval_value(chargeValue.getCharge_interval_value());
                                            chargeValueDto.setCompare_charge_parameter(chargeValue.getCompare_charge_parameter());
                                            chargeValueDto.setCompare_charge_currency_value(chargeValue.getCompare_charge_currency_value());
                                            chargeValueDto.setCompare_charge_percentage_value(chargeValue.getCompare_charge_percentage_value());
                                            chargeValueDto.setMaximum_transaction_value(chargeValue.getMaximum_transaction_value());
                                            chargeValueDto.setMinimum_transaction_value(chargeValue.getMinimum_transaction_value());
                                            chargeValues.add(chargeValueDto);
                                        });
                            }

                            if (chargeResponseBodyDto.getData().getCharge_applicable_taxes() != null) {
                                chargeResponseBodyDto.getData().getCharge_applicable_taxes()
                                        .forEach(applicableTax -> {
                                            ChargeApplicableTaxDto applicableTaxDto = new ChargeApplicableTaxDto();
                                            applicableTaxDto.setTaxId(UUID.fromString(applicableTax.getTax_id()));
                                            applicableTaxDto.setTaxName(applicableTax.getTax_name());
                                            taxes.add(applicableTaxDto);
                                        });
                            }

                            if (chargeResponseBodyDto.getData().getCharge_impacted_ledgers() != null) {
                                chargeResponseBodyDto.getData().getCharge_impacted_ledgers()
                                        .forEach(impactedLedger -> {
                                            ImpactedLedgerDto impactedLedgerDto = new ImpactedLedgerDto();
                                            impactedLedgerDto.setLedgerId(UUID.fromString(impactedLedger.getLedger_id()));
                                            impactedLedgerDto.setLedgerName(impactedLedger.getLedger_name());
                                            impactedLedgerDto.setLedgerCode(impactedLedger.getLedger_code());
                                            impactedLedgers.add(impactedLedgerDto);
                                        });
                            }

                            ChargeResponseDto chargeResponseDto = ChargeResponseDto.builder()
                                    .name(chargeResponseBodyDto.getData().getName())
                                    .currency(chargeResponseBodyDto.getData().getCurrency())
                                    .currencyId(chargeResponseBodyDto.getData().getCurrency_id())
                                    .charge_value(chargeValues)
                                    .impactedLedgers(impactedLedgers)
                                    .chargeApplicableTaxArray(taxes)
                                    .accountingEventType(eventName)
                                    .build();

                            listOfChargesAndTaxes.add(chargeResponseDto);
                        });
            }
        }
        return listOfChargesAndTaxes;
    }

    @SneakyThrows
    public BigDecimal calculateTotalPayableChargesOnLoan(Collection<ChargeValue> chargeValues, BigDecimal principleAmount) {
        log.info("LoanDisbursementService | calculateTotalPayableChargesOnLoan | calculate charge on loan of {}", objectMapper.writeValueAsString(chargeValues));

        BigDecimal totalCharge = BigDecimal.ZERO;

        for (ChargeValue chargeValue : chargeValues) {
            String chargeType = chargeValue.getCharge_type().toLowerCase();
            ChargeType applicableAmountType = chargeValue.getCharge_amount_type();
            BigDecimal chargeAmount = chargeValue.getCharge_amount() != null ? new BigDecimal(String.valueOf(chargeValue.getCharge_amount())) : BigDecimal.ZERO;

            switch (chargeType) {
                case FIXED_CHARGE_TYPE -> {
                    BigDecimal percentageValue = chargeValue.getCharge_amount()
                            .divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    BigDecimal perIntervalChargeAmount = chargeValue.getCharge_interval_value();

                    int totalIntervals = 0;
                    if (perIntervalChargeAmount.intValue() > 0) {
                        totalIntervals = principleAmount.divide(perIntervalChargeAmount, 3, RoundingMode.HALF_DOWN).intValue();
                    }
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(BigDecimal.valueOf(IntStream.range(0, totalIntervals)
                                    .mapToObj(interval -> perIntervalChargeAmount.multiply(percentageValue))
                                    .mapToDouble(BigDecimal::doubleValue)
                                    .sum()));
                        } else {
                            totalCharge = totalCharge.add(percentageValue.multiply(principleAmount));
                        }
                    } else {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(chargeAmount.multiply(new BigDecimal(totalIntervals)));
                        } else {
                            totalCharge = totalCharge.add(chargeValue.getCharge_amount());
                        }
                    }
                }
                case VARIABLE_CHARGE_TYPE -> {
                    BigDecimal perIntervalChargeAmount = chargeValue.getCharge_interval_value();
                    BigDecimal maximumTransactionValue = chargeValue.getMaximum_transaction_value();
                    BigDecimal minimumTransactionValue = chargeValue.getMinimum_transaction_value();

                    if (principleAmount.compareTo(minimumTransactionValue) <= 0) {
                        continue;
                    }

                    boolean principalWithinTransactionRange = principleAmount.compareTo(minimumTransactionValue) > 0 && principleAmount.compareTo(maximumTransactionValue) < 0;
                    BigDecimal totalIntervals = BigDecimal.ZERO;
                    if (perIntervalChargeAmount.intValue() > 0) {
                        totalIntervals = maximumTransactionValue.subtract(minimumTransactionValue)
                                .divide(perIntervalChargeAmount, DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    }
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        BigDecimal percentageValue = chargeValue.getCharge_amount()
                                .divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

                        if (principalWithinTransactionRange && perIntervalChargeAmount.intValue() > 0) {
                            totalIntervals = principleAmount.subtract(minimumTransactionValue).divide(perIntervalChargeAmount, DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                        }
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(minimumTransactionValue.multiply(percentageValue).multiply(totalIntervals));
                        } else {
                            totalCharge = totalCharge.add(percentageValue.multiply(maximumTransactionValue.subtract(minimumTransactionValue)));
                        }
                    } else {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(chargeAmount.multiply(totalIntervals));
                        } else {
                            totalCharge = totalCharge.add(chargeValue.getCharge_amount());
                        }
                    }
                }
                case COMPARE_CHARGE_TYPE -> {
                    BigDecimal percentageValue = chargeValue.getCompare_charge_percentage_value()
                            .divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    chargeAmount = chargeValue.getCompare_charge_currency_value();
                    BigDecimal computedPercentageCharge = percentageValue.multiply(principleAmount);

                    if (chargeValue.getCompare_charge_parameter().equalsIgnoreCase(LARGEST_OF_COMPARE_PARAMETER)) {
                        totalCharge = totalCharge.add(computedPercentageCharge.max(chargeAmount));
                    } else {
                        totalCharge = totalCharge.add(computedPercentageCharge.min(chargeAmount));
                    }
                }
            }
        }
        return totalCharge;
    }


    public ChargeAndTaxModel createChargeObjectAppendToCollections(LoanDetailDto loanDetailDto, LoanTranchModel disbursementModel,
                                                                   ChargeResponseDto charge, BigDecimal totalPayableCharge) {

        ChargeValue chargeValue = charge.getCharge_value().stream().findFirst().get();
        ChargeAndTaxModel chargeModel = new ChargeAndTaxModel();
        chargeModel.setName(charge.getName());
        chargeModel.setChargeAmountType(chargeValue.getCharge_amount_type().name());
        chargeModel.setCharge(totalPayableCharge);
        chargeModel.setLedger(charge.getImpactedLedgers().get(0).getLedgerCode());
        chargeModel.setDescription("Upfront " + charge.getName() + " on loan disbursement");
        chargeModel.setInitiateChargeDeduction(true);
        chargeModel.setJournalPosted(false);
        chargeModel.setDisbursementId(disbursementModel);
        chargeModel.setCreatedBy(SYSTEM_NAME);
        chargeModel.setCreatedById(loanDetailDto.getCreatedById());
        chargeModel.setDateCreated(LocalDateTime.now());
        if (disbursementModel != null && disbursementModel.getLoanId() != null) {
            chargeModel.setLoanId(disbursementModel.getLoanId());
        }
        return chargeModel;
    }

    public BigDecimal calculateTotalPayableTaxChargeOnLoan(Collection<TaxResponseBodyDto.TaxData.TaxValue> applicableTaxValues,
                                                           BigDecimal principleAmount) {

        BigDecimal totalTax = BigDecimal.ZERO;
        for (TaxResponseBodyDto.TaxData.TaxValue taxValue : applicableTaxValues) {
            if (taxValue.getTax_amount() != null) {
                String taxType = taxValue.getTax_type().toLowerCase();
                ChargeType applicableAmountType = taxValue.getTax_amount_type();
                BigDecimal taxAmount = taxValue.getTax_amount() != null ? new BigDecimal(taxValue.getTax_amount()) : BigDecimal.ZERO;

                switch (taxType) {
                    case FIXED_TAX_TYPE -> {
                        BigDecimal perIntervalTaxAmount = taxValue.getTax_interval_value() != null ? new BigDecimal(taxValue.getTax_interval_value()) : BigDecimal.ZERO;
                        int totalIntervals = 0;
                        if (perIntervalTaxAmount.intValue() > 0) {
                            totalIntervals = principleAmount.divide(perIntervalTaxAmount, 3, RoundingMode.HALF_DOWN).intValue();
                        }
                        if (applicableAmountType.equals(ChargeType.Percent)) {
                            BigDecimal percentageValue = new BigDecimal(taxValue.getTax_amount()).divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);

                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(BigDecimal.valueOf(
                                        IntStream.range(0, totalIntervals)
                                                .mapToObj(interval -> perIntervalTaxAmount.multiply(percentageValue))
                                                .mapToDouble(BigDecimal::doubleValue)
                                                .sum()));
                                totalTax = totalTax.add(principleAmount.remainder(perIntervalTaxAmount).multiply(percentageValue));
                            } else {
                                totalTax = totalTax.add(percentageValue.multiply(principleAmount));
                            }
                        } else {
                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(taxAmount.multiply(new BigDecimal(totalIntervals)));
                            } else {
                                totalTax = totalTax.add(new BigDecimal(String.valueOf(taxAmount)));
                            }
                        }
                    }
                    case VARIABLE_TAX_TYPE -> {
                        if (principleAmount.compareTo(new BigDecimal(taxValue.getMinimum_transaction_value() != null ? taxValue.getMinimum_transaction_value() : "0.0")) <= 0) {
                            continue;
                        }

                        BigDecimal perIntervalTaxAmount = new BigDecimal(taxValue.getTax_interval_value());
                        BigDecimal maximumTransactionValue = new BigDecimal(taxValue.getMaximum_transaction_value() != null ? taxValue.getMaximum_transaction_value() : "0.0");
                        BigDecimal minimumTransactionValue = new BigDecimal(taxValue.getMinimum_transaction_value() != null ? taxValue.getMinimum_transaction_value() : "0.0");

                        boolean isPrincipalWithinTransactionRange = principleAmount.compareTo(minimumTransactionValue) > 0 && principleAmount.compareTo(maximumTransactionValue) < 0;
                        BigDecimal totalIntervals = BigDecimal.ZERO;
                        if (principleAmount.compareTo(maximumTransactionValue) > 0 && perIntervalTaxAmount.intValue() > 0) {
                            totalIntervals = maximumTransactionValue.subtract(minimumTransactionValue).divide(perIntervalTaxAmount, 3, RoundingMode.HALF_DOWN);
                        } else if (isPrincipalWithinTransactionRange && perIntervalTaxAmount.intValue() > 0) {
                            totalIntervals = principleAmount.subtract(minimumTransactionValue).divide(perIntervalTaxAmount, 3, RoundingMode.HALF_DOWN);
                        }
                        if (applicableAmountType.equals(ChargeType.Percent)) {
                            BigDecimal percentageValue = new BigDecimal(taxValue.getTax_amount()).divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);

                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(BigDecimal.valueOf(
                                        IntStream.range(0, totalIntervals.intValue())
                                                .mapToObj(interval -> minimumTransactionValue.multiply(percentageValue))
                                                .mapToDouble(BigDecimal::doubleValue)
                                                .sum()));
                            } else {
                                totalTax = totalTax.add(percentageValue.multiply(maximumTransactionValue.subtract(minimumTransactionValue)));
                            }
                        } else {
                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(taxAmount.multiply(totalIntervals));
                            } else {
                                totalTax = totalTax.add(new BigDecimal(String.valueOf(taxAmount)));
                            }
                        }
                    }
                    case COMPARE_TAX_TYPE -> {
                        BigDecimal percentageValue = new BigDecimal(taxValue.getCompare_tax_percentage_value() != null ? taxValue.getCompare_tax_percentage_value() : "0.0").divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);
                        BigDecimal computedPercentageCharge = percentageValue.multiply(principleAmount);
                        totalTax = totalTax.add(computedPercentageCharge.max(new BigDecimal(String.valueOf(taxAmount))));
                    }
                }
            }
        }
        return CommonUtil.roundBigDecimalAmount(totalTax);
    }

    public ChargeAndTaxModel createTaxObjectAppendToCollections(LoanDetailDto loanDetailDto, LoanTranchModel disbursementModel,
                                                                TaxResponseBodyDto taxResponseBodyDto, BigDecimal totalTaxCharge) {

        ChargeAndTaxModel chargeModel = new ChargeAndTaxModel();
        chargeModel.setName(taxResponseBodyDto.getData().getName());
        chargeModel.setCharge(totalTaxCharge);
        chargeModel.setLedger(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code());
        chargeModel.setDescription("Upfront Tax on loan disbursement");
        chargeModel.setDescription("Tax charge for :" + taxResponseBodyDto.getData().getName());
        chargeModel.setInitiateChargeDeduction(true);
        chargeModel.setJournalPosted(false);
        chargeModel.setDisbursementId(disbursementModel);
        chargeModel.setCreatedBy(SYSTEM_NAME);
        chargeModel.setCreatedById(loanDetailDto.getCreatedById());
        chargeModel.setDateCreated(LocalDateTime.now());
        if (disbursementModel != null && disbursementModel.getLoanId() != null) {
            chargeModel.setLoanId(disbursementModel.getLoanId());
        }
        return chargeModel;
    }


    public void applyUpfrontChargeDeductionsOnLoanDisbursed(final LoanDetailDto loanDetailDto, final LoanTranchModel loanDisbursement,
                                                            BigDecimal approvedPrincipleAmount, ProductResponseDto productResponseDto,
                                                            AccountEventEnum eventName, List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries,
                                                            List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries, Collection<ChargeAndTaxModel> chargeAndTaxModels) {

        List<ChargeResponseDto> listOfChargesAndTaxes;
        log.info("loanDetailDto.isApplyDefaultProductFees(): " + loanDetailDto.isApplyDefaultProductFees());

        try {
            if (loanDetailDto.isApplyDefaultProductFees()) {
                listOfChargesAndTaxes = formulateChargeResponseDto(productResponseDto, eventName);
            } else {
                listOfChargesAndTaxes = chargeService.getAllChargesByLoanIdOrRequestId(loanDetailDto.getId());
            }
            if (listOfChargesAndTaxes != null && !listOfChargesAndTaxes.isEmpty()) {
                log.info("LoanDisbursementService | applyUpfrontChargeDeductionsOnLoanDisbursed | chargeAndTaxResponseDto | object: {}", objectMapper.writeValueAsString(listOfChargesAndTaxes));
                listOfChargesAndTaxes.stream()
                        .filter((charge) -> charge.getAccountingEventType().equals(eventName) && charge.getCharge_value() != null)
                        .forEach((charge) -> {

                            BigDecimal totalPayableCharge = calculateTotalPayableChargesOnLoan(charge.getCharge_value(), approvedPrincipleAmount);
                            String disbursementType = (loanDetailDto.isTranchEnabled() ? "Tranch Disbursement" : "Principal Disbursement");

                            // If charge is > 0 then create a journal for the charge
                            if (totalPayableCharge.compareTo(BigDecimal.ZERO) > 0) {
                                ImpactedLedgerDto ledger = extractAccountLedger(charge.getImpactedLedgers());
                                if (ledger != null && ledger.getLedgerCode() != null) {
                                    String revenueLedger = ledger.getLedgerCode();
                                    TransactionJournalDto.CreditEntries chargeCreditEntry = TransactionJournalDto.CreditEntries.builder()
                                            .creditAmount(roundBigDecimalAmount(totalPayableCharge))
                                            .creditNarration(String.format("%s - %s - Loan Ref: %s ", disbursementType, charge.getName(), loanDetailDto.getLoanAccount()))
                                            .creditAccountNumber(revenueLedger)
                                            .build();

                                    // create debit entry - that will later be posted to the journal
                                    TransactionJournalDto.DebitEntries chargeDebitEntry = TransactionJournalDto.DebitEntries.builder()
                                            .debitAmount(roundBigDecimalAmount(totalPayableCharge))
                                            .debitNarration(String.format("%s - %s deduction for Loan Ref: %s ", disbursementType, charge.getName(), loanDetailDto.getLoanAccount()))
                                            .debitAccountNumber(loanDetailDto.getPrimaryAccount())
                                            .build();

                                    chargeAndTaxCreditEntries.add(chargeCreditEntry);
                                    chargeAndTaxDebitEntries.add(chargeDebitEntry);

                                    // create a chargeAndTax object representing the transaction that will later be logged into the database
                                    ChargeAndTaxModel chargeModel = createChargeObjectAppendToCollections(loanDetailDto, loanDisbursement, charge, totalPayableCharge);
                                    chargeAndTaxModels.add(chargeModel);

                                    // if this charge is subject to tax, then calculate the tax amount and create a journal for each of the applicable tax.
                                    if (charge.getChargeApplicableTaxArray() != null) {
                                        charge.getChargeApplicableTaxArray().stream()
                                                .forEach((applicableTax) -> {
                                                    String accessToken = CommonUtil.getCurrentUserToken();

                                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTaxId().toString(), CommonUtil.prependBearerToAccessToken(accessToken));
                                                    if (taxResponseBodyDto != null) {
                                                        BigDecimal totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), totalPayableCharge);

                                                        Optional<TaxResponseBodyDto.TaxData.TaxImpactedLedger> taxLedger = CommonUtil
                                                                .getTaxLedgerCode(taxResponseBodyDto.getData().getTax_impacted_ledgers());

                                                        if (taxLedger.isPresent() && totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {
                                                            TransactionJournalDto.CreditEntries taxCreditEntry = TransactionJournalDto.CreditEntries.builder()
                                                                    .creditAmount(roundBigDecimalAmount(totalPayableTax))
                                                                    .creditNarration(String.format("%s - %s applicable to - Loan Ref: %s ", disbursementType, applicableTax.getTaxName(), loanDetailDto.getLoanAccount()))
                                                                    .creditAccountNumber(taxLedger.get().getLedger_code())
                                                                    .build();

                                                            TransactionJournalDto.DebitEntries taxDebitEntry = TransactionJournalDto.DebitEntries.builder()
                                                                    .debitAmount(roundBigDecimalAmount(totalPayableTax))
                                                                    .debitNarration(String.format("%s - %s applicable to  - Loan Ref: %s ", disbursementType, applicableTax.getTaxName(), loanDetailDto.getLoanAccount()))
                                                                    .debitAccountNumber(loanDetailDto.getPrimaryAccount())
                                                                    .build();

                                                            chargeAndTaxCreditEntries.add(taxCreditEntry);
                                                            chargeAndTaxDebitEntries.add(taxDebitEntry);

                                                            // create a tax object representing the transaction that will later be logged into the database
                                                            ChargeAndTaxModel taxModel = createTaxObjectAppendToCollections(loanDetailDto, loanDisbursement, taxResponseBodyDto, totalPayableTax);
                                                            chargeAndTaxModels.add(taxModel);
                                                        }
                                                    }
                                                });
                                    }
                                }
                            }
                        });
            }
        } catch (Exception exception) {
            log.error("LoanDisbursementService | applyUpfrontChargeDeductionsOnLoanDisbursed | Exception occurred calculating disbursement charges {}", exception.getLocalizedMessage());
        }
    }

    @Transactional
    public void applyUpfrontTaxDeductionsOnLoanDisbursed(final LoanDetailDto loanDetailDto, final LoanTranchModel disbursementModel,
                                                         BigDecimal approvedPrincipleAmount, final ProductResponseDto productResponseDto,
                                                         AccountEventEnum eventName, List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries,
                                                         List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries, Collection<ChargeAndTaxModel> chargeAndTaxModels) {

        String accessToken = CommonUtil.getCurrentUserToken();
        String disbursementType = (loanDetailDto.isTranchEnabled() ? "Tranch Disbursement" : "Principal Disbursement");

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  Iterate through all applied tax, calculate the tax amount charged, create a journal and add to the customerJournalList
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            if (taxResponseBodyDto != null) {
                                BigDecimal totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), approvedPrincipleAmount);

                                Optional<TaxResponseBodyDto.TaxData.TaxImpactedLedger> taxLedger = CommonUtil
                                        .getTaxLedgerCode(taxResponseBodyDto.getData().getTax_impacted_ledgers());

                                // If totalPayableTax is > 0 then create a journal for the charge
                                if (taxLedger.isPresent() && totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {
                                    TransactionJournalDto.CreditEntries taxCreditEntry = TransactionJournalDto.CreditEntries.builder()
                                            .creditAmount(roundBigDecimalAmount(totalPayableTax))
                                            .creditNarration(String.format("%s - %s - Loan: %s - Loan Ref: %s", disbursementType, tax.getChargeName(), loanDetailDto.getLoanProductName(), loanDetailDto.getLoanAccount()))
                                            .creditAccountNumber(taxLedger.get().getLedger_code())
                                            .build();

                                    TransactionJournalDto.DebitEntries taxDebitEntry = TransactionJournalDto.DebitEntries.builder()
                                            .debitAmount(roundBigDecimalAmount(totalPayableTax))
                                            .debitNarration(String.format("%s - %s deduction on - Loan: %s - Loan Ref: %s", disbursementType, tax.getChargeName(), loanDetailDto.getLoanProductName(), loanDetailDto.getLoanAccount()))
                                            .debitAccountNumber(loanDetailDto.getPrimaryAccount())
                                            .build();

                                    chargeAndTaxCreditEntries.add(taxCreditEntry);
                                    chargeAndTaxDebitEntries.add(taxDebitEntry);

                                    // create a chargeAndTax object representing the transaction that will later be logged into the database
                                    ChargeAndTaxModel taxModel = createTaxObjectAppendToCollections(loanDetailDto, disbursementModel, taxResponseBodyDto, totalPayableTax);
                                    chargeAndTaxModels.add(taxModel);
                                }
                            }
                        });
            }
        }
    }


    /**
     * Prepares journal entries for a tranche
     */
    private void prepareJournalEntriesForTranche(
            LoanTranchModel tranchRequest, LoanRequestModel loanRequest, LoanDetailDto loanDetailDto,
            BigDecimal approvedPrincipleAmount, ProductResponseDto productResponseDto, AccountEventEnum eventName,
            UserProfileDto userProfile, AuditMetaInfoDto auditMetaInfoDto,
            List<TransactionJournalDto.CreditEntries> principalDisbursementCreditEntries,
            List<TransactionJournalDto.DebitEntries> principalDisbursementDebitEntries,
            List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries,
            List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries,
            Collection<ChargeAndTaxModel> chargeAndTaxModels,
            Collection<LoanTranchModel> updatedTranchModels,
            String disbursementType) {

        // Determine recipient account number
        String recipientAccountNumber = loanDetailDto.getIsDisbursementToOtherAccount()
                ? loanRequest.getOtherAcctNo() : loanRequest.getDisburseAcct();

        // Create principal disbursement entries
        TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                .creditAmount(roundBigDecimalAmount(tranchRequest.getAmount()))
                .creditAccountNumber(recipientAccountNumber)
                .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s ",
                        disbursementType, loanRequest.getProductName(), loanRequest.getLoanAccount()))
                .build();

        TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
                .debitAmount(roundBigDecimalAmount(tranchRequest.getAmount()))
                .debitAccountNumber(loanRequest.getLoanAccount())
                .debitNarration(String.format("%s - Loan: %s - Loan Ref: %s ",
                        disbursementType, loanRequest.getProductName(), loanRequest.getLoanAccount()))
                .build();

        principalDisbursementCreditEntries.add(creditEntry);
        principalDisbursementDebitEntries.add(debitEntry);

        // Update audit info
        auditMetaInfoDto.setDebitAccountLedgers(loanRequest.getLoanAccount());
        auditMetaInfoDto.setCreditAccountLedgers(recipientAccountNumber);

        // Update tranche metadata
        tranchRequest.setCreatedById(userProfile.getId());
        tranchRequest.setCreatedBy(getUsername(userProfile));
        tranchRequest.setDateCreated(LocalDateTime.now());
        updatedTranchModels.add(tranchRequest);

        // For first tranche only, apply charges and taxes
        if (tranchRequest.getTranchId() == 1) {
            // Apply upfront charges
            applyUpfrontChargeDeductionsOnLoanDisbursed(
                    loanDetailDto, tranchRequest, approvedPrincipleAmount, productResponseDto,
                    eventName, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, chargeAndTaxModels);

            // Apply upfront taxes
            applyUpfrontTaxDeductionsOnLoanDisbursed(
                    loanDetailDto, tranchRequest, approvedPrincipleAmount, productResponseDto,
                    eventName, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, chargeAndTaxModels);
        }
    }

    /**
     * Prepares all data needed for disbursement
     */
    private DisbursementData prepareDisbursementData(LoanRequestModel loanRequest, Collection<LoanTranchModel> tranches,
                                                     AuditMetaInfoDto auditMetaInfoDto) throws Exception {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        AccountEventEnum eventName = AccountEventEnum.Disbursement;

        // Initialize data containers
        Collection<LoanTranchModel> updatedTranchModels = new HashSet<>();
        List<TransactionJournalDto.CreditEntries> principalDisbursementCreditEntries = new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> principalDisbursementDebitEntries = new ArrayList<>();
        List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries = new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries = new ArrayList<>();
        Collection<ChargeAndTaxModel> chargeAndTaxModels = new HashSet<>();
        Collection<EquityContributionModel> equityContributionModels = new HashSet<>();
        List<String> successfulJournalTransactionIds = new LinkedList<>();

        // Calculate approved principal amount
        BigDecimal approvedPrincipleAmount = loanRequest.getPrincipal();
        if ((LoanRequestType.RESTRUCTURING.equals(loanRequest.getLoanRequestType()) ||
                LoanRequestType.MODIFICATION.equals(loanRequest.getLoanRequestType()))
                && loanRequest.getDisburseAmount() != null) {
            approvedPrincipleAmount = loanRequest.getDisburseAmount();
        }

        // Determine disbursement type
        String disbursementType = (loanRequest.isTranchedDisbursementEnabled() ? "Tranch Disbursement" : "Principal Disbursement");

        // Create loan detail DTO
        LoanDetailDto loanDetailDto = createLoanDetailDto(loanRequest);

        // Check equity contribution if required
        boolean isEquityContributionSufficientlyFunded = false;
        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loanRequest.getProductId());

        if (loanRequest.getStatus() != null && loanRequest.getStatus().equals(LoanStatus.APPROVED)
                && productResponseDto != null && productResponseDto.getResponseData() != null
                && productResponseDto.getResponseData().getProductEligibilityCriteria() != null
                && productResponseDto.getResponseData().getProductEligibilityCriteria().isRequireEquityContrib()) {
            loanRequest.setEquityContributionRequired(true);
            isEquityContributionSufficientlyFunded = isEquityContributionFunded(loanRequest);
        }

        // Process eligible tranches
        BigDecimal finalApprovedPrincipleAmount = approvedPrincipleAmount;
        tranches.stream()
                .filter(tranchRequest -> isEligibleForDisbursement(tranchRequest, loanRequest))
                .forEach(tranchRequest -> {
                    // Prepare journal entries for this tranche
                    prepareJournalEntriesForTranche(
                            tranchRequest, loanRequest, loanDetailDto, finalApprovedPrincipleAmount,
                            productResponseDto, eventName, userProfile, auditMetaInfoDto,
                            principalDisbursementCreditEntries, principalDisbursementDebitEntries,
                            chargeAndTaxCreditEntries, chargeAndTaxDebitEntries,
                            chargeAndTaxModels, updatedTranchModels, disbursementType
                    );
                });

        return DisbursementData.builder()
                .updatedTranchModels(updatedTranchModels)
                .principalDisbursementCreditEntries(principalDisbursementCreditEntries)
                .principalDisbursementDebitEntries(principalDisbursementDebitEntries)
                .chargeAndTaxCreditEntries(chargeAndTaxCreditEntries)
                .chargeAndTaxDebitEntries(chargeAndTaxDebitEntries)
                .chargeAndTaxModels(chargeAndTaxModels)
                .equityContributionModels(equityContributionModels)
                .successfulJournalTransactionIds(successfulJournalTransactionIds)
                .isEquityContributionSufficientlyFunded(isEquityContributionSufficientlyFunded)
                .approvedPrincipleAmount(approvedPrincipleAmount)
                .disbursementType(disbursementType)
                .loanDetailDto(loanDetailDto)
                .build();
    }

    @Data
    @Builder
    private static class DisbursementData {
        private Collection<LoanTranchModel> updatedTranchModels;
        private List<TransactionJournalDto.CreditEntries> principalDisbursementCreditEntries;
        private List<TransactionJournalDto.DebitEntries> principalDisbursementDebitEntries;
        private List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries;
        private List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries;
        private Collection<ChargeAndTaxModel> chargeAndTaxModels;
        private Collection<EquityContributionModel> equityContributionModels;
        private List<String> successfulJournalTransactionIds;
        private boolean isEquityContributionSufficientlyFunded;
        private BigDecimal approvedPrincipleAmount;
        private String disbursementType;
        private LoanDetailDto loanDetailDto;
    }

    private void validatePortfolioLimit(LoanRequestModel loanRequest) {
        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loanRequest.getProductId());
        LoanDto loanDto = modelMapper.map(loanRequest, LoanDto.class);
        boolean isValidationSuccess = commonUtil.validatePortfolio(productResponseDto, loanDto, true);

        if (!isValidationSuccess) {
            throw new BadRequestException("The booked loans exceed the portfolio limit. Please try with smaller principal amounts.");
        }
    }

    private boolean handleSpecialLoanCases(LoanRequestModel loanRequest, Collection<LoanTranchModel> tranches,
                                           Map<String, String> loanMap, AuditMetaInfoDto auditMetaInfoDto) throws Exception {
        // Case 1: Credit Line loans
        if (loanRequest.isCreditLine()) {
            persistLoanUpdates(loanRequest, tranches, loanMap, auditMetaInfoDto,
                    new HashSet<>(), null, null, new HashSet<>(), new HashSet<>());
            return true;
        }

        // Case 2: AdhocTranche with no tranches to disburse
        if (TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod()) &&
                (tranches == null || tranches.isEmpty())) {
            log.info("LoanDisbursementService | handleSpecialLoanCases | No tranches to disburse found on this tranched loan request [{}]. " +
                    "Updating the loan's Status & ApplicationStage to 'APPROVED'", loanRequest.getRequestId());
            updateLoanRequestAndCreateLoanRecord(loanRequest, tranches, auditMetaInfoDto, loanMap);
            return true;
        }

        return false; // No special case handled
    }

    private void updateChargesWithLoanId(UUID loanRequestId, UUID loanId) {
        try {
            if (loanId != null && loanRequestId != null) {
                List<ChargeModel> charges = chargeModelRepository.findAllByLoanRequestId(loanRequestId);
                if (!charges.isEmpty()) {
                    List<ChargeModel> updatedCharges = charges.stream()
                            .filter(charge -> StringUtils.isNotEmpty(String.valueOf(charge.getLoanId())))
                            .map(charge -> {
                                charge.setLoanId(loanId);
                                return charge;
                            }).collect(Collectors.toList());
                    chargeModelRepository.saveAll(updatedCharges);
                }
            }
        } catch (Exception exception) {
            log.error("LoanDisbursementService | updateChargesWithLoanId | Exception {}", exception.getLocalizedMessage());
        }
    }

    private void updateLoanRestructureWithLoanId(LoanRequestModel loanRequestModel, LoanModel loanModel, UserProfileDto userProfile) {

        Optional<LoanRestructuring> optionalLoanRestructuring = loanRestructuringRepository.findByLoanRequestId(loanRequestModel.getRequestId());
        if (optionalLoanRestructuring.isEmpty()) {
            log.error("LoanRestructuring not found for loanRequestId: {}", loanRequestModel.getRequestId());
            return;
        }

        String modifier = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        LoanRestructuring loanRestructuring = optionalLoanRestructuring.get();
        loanRestructuring.setLoanId(loanModel.getLoanId());
        loanRestructuring.setLastModifiedBy(modifier);
        loanRestructuring.setLastModifiedDate(getCurrentTimestamp());
        loanRestructuring.setLastModifiedById(userProfile.getId());
        loanRestructuringRepository.save(loanRestructuring);
    }

    private void updateLoanCollateralWithLoanId(UUID requestId, UUID loanId) {
        loanAssetRepository.findAllByRequestId(requestId).stream()
                .peek(loanRequest -> {
                    loanRequest.setLoanId(loanId);
                    loanRequest.setIsRequest(false);
                })
                .forEach(loanAssetRepository::save);
    }

    private void updateAdditionalFacilityDetailsWithLoanId(UUID requestId, UUID loanId) {
        additionalFacilityDetailsRepo.findByRequestId(requestId).stream()
                .peek(additionalDetails -> additionalDetails.setLoanId(loanId))
                .forEach(additionalFacilityDetailsRepo::save);
    }

    private void updateAndSaveDisbursements(LoanRequestModel loanRequest, Collection<LoanTranchModel> updatedLoanDisbursementModels, String customerJournalRequestString,
                                            JournalResponseStatus journalStatusResponse) {
        updatedLoanDisbursementModels
                .forEach(disbursement -> {
                    disbursement.setJournal_request_body(customerJournalRequestString);
                    disbursement.setJournal_response_body(journalStatusResponse.getJournal_response_body());
                    disbursement.setDisbursementStatus(journalStatusResponse.is_posting_success() ? DisbursementStatusEnum.DISBURSED : DisbursementStatusEnum.PENDING);
                    disbursement.setDisbursed(journalStatusResponse.is_posting_success());
                    loanTranchRepository.save(disbursement);
                });
    }

    private void updateAndSaveChargesAndTaxes(LoanRequestModel loanRequest, String customerJournalRequestString,
                                              JournalResponseStatus journalStatusResponse, Collection<ChargeAndTaxModel> chargeAndTaxModels) {
        chargeAndTaxModels
                .forEach(chargeAndTaxModel -> {
                    chargeAndTaxModel.setJournalPosted(journalStatusResponse.is_posting_success());
                    chargeAndTaxModel.setChargeTaxRequestJson(customerJournalRequestString);
                    chargeAndTaxModel.setChargeTaxResponseJson(journalStatusResponse.getJournal_response_body());
                    chargeAndTaxModel.setDateCreated(LocalDateTime.now());
                    chargeAndTaxModel.setCreatedBy(loanRequest.getCreatedBy());
                    chargeAndTaxModel.setCreatedById(loanRequest.getCreatedById());
                    chargeAndTaxModel.setLoanId(loanRequest.getLoanId());
                    chargesAndTaxesRepository.save(chargeAndTaxModel);
                });
    }


    @Transactional
    public void persistLoanUpdates(LoanRequestModel loanRequest, Collection<LoanTranchModel> loanDisbursements,
                                   Map<String, String> loanMap,
                                   AuditMetaInfoDto auditMetaInfoDto,
                                   Collection<LoanTranchModel> updatedLoanDisbursementModels, JournalResponseStatus journalStatusResponse, String customerJournalRequestString,
                                   Collection<EquityContributionModel> equityContributionModels, Collection<ChargeAndTaxModel> chargeAndTaxModels) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        UUID loanId = loanRequest.getLoanId();
        LoanModel updatedLoanModel = null;
        try {
            if (LoanRequestType.TRANCH_ADDITION.equals(loanRequest.getLoanRequestType())) {
                Collection<LoanTranchModel> tranchModels = loanTranchRepository.saveAll(loanRequest.getTranches());
                loanRequest.setTranches(loanTranchRepository.saveAll(tranchModels));
                loanRequestRepository.save(loanRequest);
                updateChargesWithLoanId(loanRequest.getRequestId(), loanId);
            } else if (loanRequest.getLoanId() == null) {
                LoanModel loanModel = new LoanModel();
                BeanUtils.copyProperties(loanRequest, loanModel);
                if (TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod()) &&
                        (updatedLoanDisbursementModels == null || updatedLoanDisbursementModels.isEmpty()) || loanRequest.isCreditLine()) {
                    loanModel.setStatus(LoanStatus.APPROVED);
                    loanModel.setApplicationStage(LoanActivityState.APPROVED);
                } else {
                    loanModel.setStatus(LoanStatus.DISBURSED);
                    loanModel.setApplicationStage(LoanActivityState.PERFORMING);
                    loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
                }
                loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
                loanModel.setIsLoanRecord(true);
                loanModel.setIsLoanRequest(false);
                updatedLoanModel = loanRepository.save(loanModel);
                loanId = updatedLoanModel.getLoanId();
                updateChargesWithLoanId(loanRequest.getRequestId(), loanId);

                updateLoanRestructureWithLoanId(loanRequest, updatedLoanModel, userProfile);
                loanRequest.setLoanId(updatedLoanModel.getLoanId());
                loanRequest.setIsLoanRequest(false);
                loanRequest.setIsLoanRecord(false);
                loanRequest.setIsLoanDraft(false);
                loanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
                loanRequestRepository.save(loanRequest);
                updateLoanCollateralWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());
                updateAdditionalFacilityDetailsWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());

                auditMetaInfoDto.setLoanAmount(loanModel.getPrincipal().toString());
                auditMetaInfoDto.setLoanProductName(loanModel.getProductName());
                auditMetaInfoDto.setLoanEntryInformation(loanModel.getLoanId().toString());
                auditMetaInfoDto.setDisbursementDate(getLocalDate(loanModel.getDisburseDate()));
            }

            if (loanDisbursements != null && !loanDisbursements.isEmpty()) {
                UUID finalLoanId = loanId;
                loanDisbursements
                        .forEach(tranchModel -> {
                            tranchModel.setLoanId(finalLoanId);
                            loanTranchRepository.save(tranchModel);
                        });
            }

            Double totalDisbursedAmount;
            if (loanId != null) {
                // log transaction requests payloads and responses into the respective disbursements records & chargesAndTax records
                updateAndSaveDisbursements(loanRequest, updatedLoanDisbursementModels, customerJournalRequestString, journalStatusResponse);
                updateAndSaveChargesAndTaxes(loanRequest, customerJournalRequestString, journalStatusResponse, chargeAndTaxModels);
                if (equityContributionModels != null && equityContributionModels.size() > 0) {
                    equityContributionModels.forEach(equityContributionRepository::save);
                }

                totalDisbursedAmount = loanTranchRepository.findAllByLoanId(loanId).stream()
                        .filter(disbursement -> disbursement.getDisbursementStatus().equals(DisbursementStatusEnum.DISBURSED))
                        .mapToDouble(disbursement -> disbursement.getAmount().doubleValue())
                        .sum();

                if (totalDisbursedAmount > 0.00) {
                    boolean isTranchAddition = LoanRequestType.TRANCH_ADDITION.equals(loanRequest.getLoanRequestType());
                    LoanModel loanModel = updatedLoanModel;
                    if (isTranchAddition && loanRequest.getLoanId() != null && loanRepository.findByLoanId(loanRequest.getLoanId()).isPresent()) {
                        loanModel = loanRepository.findByLoanId(loanRequest.getLoanId()).get();
                    }

                    if (loanModel != null) {
                        loanModel.setDisburseAmount(BigDecimal.valueOf(totalDisbursedAmount));
                        loanModel.setLastModifiedBy(userProfile.getUsername());
                        loanModel.setLastModifiedById(userProfile.getId());
                        loanModel.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
                        loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
                        loanRepository.save(loanModel);
                    }
                    // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
                    if (!loanRequest.isCreditLine()) {
                        inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_DISBURSEMENT_EVENT,
                                true, loanId);
                        emailNotificationService.sendLoanDisbursementEmailNotification(updatedLoanModel, totalDisbursedAmount);
                    }
                }
            }

            //upon successful disbursement generate repayment schedule
            if (updatedLoanDisbursementModels != null && !updatedLoanDisbursementModels.isEmpty()) {
                generateRepaymentSchedule(loanId, loanMap);
            }
        } catch (Exception exception) {
            log.error("LoanDisbursementService | persistLoanDisbursementUpdatesOnSuccessfulJournalPosting | Exception occurred while updating loan request [requestId={}] | Exception {}", loanRequest.getRequestId(),
                    exception.getLocalizedMessage());
            exception.printStackTrace();
            throw exception;
        }
    }

    @Transactional
    public void updateLoanRequestAndCreateLoanRecord(LoanRequestModel loanRequest, Collection<LoanTranchModel> loanDisbursementTranches, AuditMetaInfoDto auditMetaInfoDto,
                                                     Map<String, String> loanMap) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        UUID loanId = loanRequest.getLoanId();

        if (loanRequest.getLoanId() == null && (loanDisbursementTranches == null ||
                loanDisbursementTranches.isEmpty()) &&
                TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod())) {

            LoanModel loanModel = new LoanModel();
            BeanUtils.copyProperties(loanRequest, loanModel);
            if (TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod()) &&
                    (loanDisbursementTranches == null || loanDisbursementTranches.isEmpty())) {
                loanModel.setStatus(LoanStatus.APPROVED);
                loanModel.setApplicationStage(LoanActivityState.APPROVED);
            } else {
                loanModel.setStatus(LoanStatus.DISBURSED);
                loanModel.setApplicationStage(LoanActivityState.PERFORMING);
                loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
            }
            loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
            loanModel.setIsLoanRecord(true);
            loanModel.setIsLoanRequest(false);
            LoanModel updatedLoanModel = loanRepository.save(loanModel);
            //classify loan
            commonUtil.loanPerformance(updatedLoanModel,LocalDate.now());
            loanId = updatedLoanModel.getLoanId();
            updateChargesWithLoanId(loanRequest.getRequestId(), loanId);

            updateLoanRestructureWithLoanId(loanRequest, updatedLoanModel, userProfile);
            loanRequest.setLoanId(updatedLoanModel.getLoanId());
            loanRequest.setIsLoanRequest(false);
            loanRequest.setIsLoanRecord(false);
            loanRequest.setIsLoanDraft(false);
            loanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
            loanRequestRepository.save(loanRequest);
            updateLoanCollateralWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());
            updateAdditionalFacilityDetailsWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());

            auditMetaInfoDto.setLoanAmount(loanModel.getPrincipal().toString());
            auditMetaInfoDto.setLoanProductName(loanModel.getProductName());
            auditMetaInfoDto.setLoanEntryInformation(loanModel.getLoanId().toString());
        }
//        return loanId;
    }
    private LocalDate getLongestDueDateForLoanId(Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection, UUID loanId) {
        Optional<LoanRepaymentScheduleModel> result = repaymentScheduleModelCollection.stream()
                .filter(repaymentSchedule -> repaymentSchedule.getLoanId().equals(loanId))
                .max(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate));

        return result.map(LoanRepaymentScheduleModel::getDueDate).orElse(null);
    }

    @Async
    protected void generateRepaymentSchedule(UUID loanId, Map<String, String> loanMap) {
        loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, false, false, false, false);

        Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection = loanRepaymentScheduleRepository.findByLoanId(loanId);
        LocalDate dueDate = getLongestDueDateForLoanId(repaymentScheduleModelCollection, loanId);
        loanMap.put("MaturityDate", Timestamp.valueOf(dueDate.atStartOfDay()).toString());

        Optional<LoanModel> loanOptional = loanRepository.findByLoanId(loanId);
        if (loanOptional.isPresent()) {
            LoanModel loan = loanOptional.get();
            loan.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));

            loanRepository.save(loan);
        }

    }


    /**
     * Builds a transaction journal DTO
     */
    private TransactionJournalDto buildTransactionJournalDto(
            LoanRequestModel loanRequest, String txnValueDate,
            List<TransactionJournalDto.CreditEntries> creditEntries,
            List<TransactionJournalDto.DebitEntries> debitEntries) {

        String requestId = UUID.randomUUID().toString();

        return TransactionJournalDto.builder()
                .requestId(requestId)
                .initiatedBy(loanRequest.getCreatedBy())
                .approvedBy(loanRequest.getReviewedBy())
                .transactionCategory(TRANSACTION_CATEGORY)
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(TRANSACTION_SUBSOURCE)
                .initiatedByBranchCode(loanRequest.getInitiatorBranch())
                .approvedByBranchCode(loanRequest.getReviewerBranch())
                .thirdPartySource(SYSTEM_NAME)
                .initiatedDate(getUTCDateTimeStamp())
                .currencyCode(loanRequest.getCurrency())
                .approvedDate(getUTCDateTimeStamp())
                .valueDate(txnValueDate)
                .loanContractId(loanRequest.getLoanAccount())
                .isFuture(false)
                .isCrossCurrency(false)
                .creditEntries(creditEntries)
                .debitEntries(debitEntries)
                .daoCode(loanRequest.getRelationshipOfficerCode())
                .build();
    }

    public void saveJournalPostingRequest(TransactionJournalDto dto,
                                          JournalResponseStatus responseStatus,
                                          String requestJson, String itemInJournal, String transactionId) throws JsonProcessingException {

        String journalResponseJson = objectMapper.writeValueAsString(responseStatus);

        TransactionJournalDto.DebitEntries debit = dto.getDebitEntries().get(0); // assuming 1 entry
        TransactionJournalDto.CreditEntries credit = dto.getCreditEntries().get(0); // assuming 1 entry

        JournalPostingModel journal = JournalPostingModel.builder()
                .requestId(dto.getRequestId())
                .loanContractId(dto.getLoanContractId())
                .itemInJournal(itemInJournal)
                .initiatedByBranchCode(dto.getInitiatedByBranchCode())
                .approvedByBranchCode(dto.getApprovedByBranchCode())
                .initiatedDate(dto.getInitiatedDate())
                .approvedDate(dto.getApprovedDate())
                .currency(dto.getCurrencyCode())
                .debitAccountNumber(debit.getDebitAccountNumber())
                .debitNarration(debit.getDebitNarration())
                .debitAmount(debit.getDebitAmount())
                .creditAccountNumber(credit.getCreditAccountNumber())
                .creditNarration(credit.getCreditNarration())
                .creditAmount(credit.getCreditAmount())
                .responseMessage(requestJson)
                .transactionId(responseStatus.getTransactionId())
                .responseErrorMessage(responseStatus.getError_message())
                .responseDescription(journalResponseJson)
                .paymentStatus(responseStatus.is_posting_success())
                .dateCreated(LocalDateTime.now())
                .lmPostedDate(LocalDateTime.now())
                .build();
        journalPostingRepository.save(journal);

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

    @SneakyThrows
    public JournalResponseStatus postJournalEntry(TransactionJournalDto transactionJournalDto) {

        JournalResponseStatus journalResponseStatus;
        String errors = null;
        String token =  "Bearer " + CommonUtil.getCurrentUserToken();
        String requestId = transactionJournalDto.getRequestId();
        ResponseEntity<String> response;
        try {
            log.info("postJournalEntry() invoked with payload: {}", objectMapper.writeValueAsString(transactionJournalDto));
            response = transactionJournalCreatorClient.createTransactionJournalEntry(transactionJournalDto, token);

            JsonNode journalResponseNode = getJsonNode(response);

            log.info("postJournalEntry() received response: {}", response.getBody());

            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            errors = journalResponseNode.has("Errors") ? "Errors" : "errors";
            String errorMessage = journalResponseNode.has("ErrorMessage") ? "ErrorMessage" : "errorMessage";
            String value = journalResponseNode.has("Value") ? "Value" : "value";
            String transactionId = journalResponseNode.has("TransactionId") ? "TransactionId" : "transactionId";
            String journalTransactionId;

            if (journalResponseNode.get(isSuccessLabel).asBoolean()) {
                journalTransactionId = journalResponseNode.get(value).get(transactionId).asText();
                log.info("Journal posted successfully: Success code: {} Response Message Body: {}", response.getStatusCode(), response.getBody());
            } else {
                // Addresses the issue where CAMs actually executes the transaction successfully but then returns an error in the response.
                // This code segment will query CAMs to confirm whether there is a transaction with this request Id.
                if (requestId != null && HttpStatus.INTERNAL_SERVER_ERROR.equals(response.getStatusCode())) {
                    TransactionResponseBodyDto transactionResponse = accountTransactionsRetriever.getTransactionByRequestId(requestId);
                    Optional<TransactionResponseBodyDto.Transaction> transactionOptional = transactionResponse.getTransactions()
                            .stream()
                            .filter(transaction -> CommonUtil.bigDecimalFuzzyCompare(transaction.getTransactionAmount(),
                                    transactionJournalDto.getDebitEntries()
                                            .stream().map(TransactionJournalDto.DebitEntries::getDebitAmount)
                                            .reduce(BigDecimal.ZERO, BigDecimal::add), BigDecimal.valueOf(0.01)) == 0)
                            .findFirst();
                    if (transactionOptional.isPresent()) {
                        TransactionResponseBodyDto.Transaction transaction = transactionOptional.get();
                        return JournalResponseStatus.builder()
                                .transactionId(transaction.getTransactionId())
                                .is_posting_success(true)
                                .journal_response_body(journalResponseNode.toString())
                                .build();
                    }
                }
                errors = journalResponseNode.get(errors).asText() + " | " + journalResponseNode.get(errorMessage).asText();
                log.error("An error occurred while trying to post journal transaction: Exception details: {}", errors);
                throw new InternalErrorException("An error occurred while trying to post journal transaction: Exception details: " + objectMapper.writeValueAsString(transactionJournalDto) + " | " + objectMapper.writeValueAsString(journalResponseNode));
            }
            journalResponseStatus = JournalResponseStatus.builder()
                    .transactionId(journalTransactionId)
                    .is_posting_success(journalResponseNode.get(isSuccessLabel).asBoolean())
                    .journal_response_body(journalResponseNode.toString())
                    .error_message(errors)
                    .build();

        } catch (Exception exception) {
            log.error("An error occurred while trying to post journal transaction: Exception details: {},  {}", (StringUtils.isEmpty(errors) ? exception.getLocalizedMessage() : errors), objectMapper.writeValueAsString(transactionJournalDto));
            throw exception;
        }
        return journalResponseStatus;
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

    //sb - equityContribution
    /**
     * validate the type of disbursement:
     * 1. TO CUSTOMER PRIMARY ACCOUNT
     * {
     *  check if primary account is funded with equity contribution.
     *  If Ok, disburse the full principle amount to the customer primary account
     * }
     *
     * 2. OTHER CUSTOMER ACCOUNT
     *  Validate customer pri. A/C for equity contribution
     *  DR loanAccount with principle amount & CR customer pri. A/C
     *
     *  DR customer pri. A/C with principle + equity
     *  CR Disbursement A/C with principle + equity
     */
    private JournalResponseStatus transferEquityContributionAndPrincipalAmountToCustomerOtherAccount(LoanRequestModel loanRequest, List<TransactionJournalDto.CreditEntries> primaryCreditEntries, List<TransactionJournalDto.DebitEntries> primaryDebitEntries, Collection<EquityContributionModel> equityContributionModels) {
        log.info("LoanDisbursementService | transferEquityContributionAmount |  initiating equity contribution deductions for loan request id [{}] ", loanRequest.getRequestId());
        JournalResponseStatus journalResponse = null;
        Optional<EquityContributionModel> equity = equityContributionRepository.findEquityByRequestId(loanRequest.getRequestId());
        if ((loanRequest.getEquityContribution() != null && loanRequest.getEquityContribution().intValue() > 0) && (equity.isEmpty() || !equity.get().isTransactionSuccess())
            //&& isDisbursementToOtherCustomerAccount(loanRequest)
        ) {
            try {
                BigDecimal equityAmount = BigDecimal.valueOf(loanRequest.getEquityContribution().doubleValue());//loanRequest.getPrincipal().multiply(new BigDecimal(loanRequest.getEquityContribution()).divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP));
                log.info("LoanDisbursementService | transferEquityContributionAmount | equityAmount: {}", equityAmount);

                BigDecimal totalDisbursementAmount = equityAmount.add(loanRequest.getPrincipal());
                TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                        .creditAmount(roundBigDecimalAmount(totalDisbursementAmount))
                        .creditNarration(String.format("%s - Equity contribution -  Loan: %s - Loan Ref: %s", AccountEventEnum.Disbursement, loanRequest.getProductName(), loanRequest.getLoanAccount()))
                        .creditAccountNumber(loanRequest.getOtherAcctNo())
                        .build();

                TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
                        .debitAmount(roundBigDecimalAmount(totalDisbursementAmount))
                        .debitNarration(String.format("%s - Equity contribution -  Loan: %s - Loan Ref: %s", AccountEventEnum.Disbursement, loanRequest.getProductName(), loanRequest.getLoanAccount()))
                        .debitAccountNumber(loanRequest.getAcctNo())
                        .build();
                primaryCreditEntries.add(creditEntry);
                primaryDebitEntries.add(debitEntry);
                TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
                        .requestId(UUID.randomUUID().toString())
                        .initiatedBy(loanRequest.getCreatedBy())
                        .approvedBy(loanRequest.getReviewedBy())
                        .transactionCategory(TRANSACTION_CATEGORY)
                        .transactionSource(TRANSACTION_SOURCE)
                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                        .initiatedByBranchCode(loanRequest.getInitiatorBranch())
                        .approvedByBranchCode(loanRequest.getReviewerBranch()) // need to change this
                        .thirdPartySource(SYSTEM_NAME)
                        .initiatedDate(getUTCDateTimeStamp())
                        .currencyCode(loanRequest.getCurrency())
                        .approvedDate(getUTCDateTimeStamp())
                        .valueDate(getUTCDateTimeStamp())
                        .loanContractId(loanRequest.getLoanAccount())
                        .isFuture(false)
                        .isCrossCurrency(false)
                        .creditEntries(primaryCreditEntries)
                        .debitEntries(primaryDebitEntries)
                        .build();

                log.info("LoanDisbursementService | transferEquityContributionAmount | customerJournalDto: {}",objectMapper.writeValueAsString(transactionJournalDto));

                journalResponse = postJournalEntry(transactionJournalDto);
                // logs the transaction in equity_contribution table
                EquityContributionModel equityContributionModel = new EquityContributionModel();
                equityContributionModel.setRequestId(loanRequest.getRequestId());
                equityContributionModel.setJournal_request_body(getCustomerJournalString(transactionJournalDto));
                equityContributionModel.setJournal_response_body(journalResponse.getJournal_response_body());
                equityContributionModel.setDateCreated(LocalDateTime.now());
                equityContributionModel.setCreatedBy(SYSTEM_NAME);
                equityContributionModel.setCreatedById(loanRequest.getReviewedById());
                equityContributionModel.setTransactionSuccess(journalResponse.is_posting_success());
                equityContributionModel.setTransactionReversed(false);
                equityContributionModels.add(equityContributionModel);
                log.info("LoanDisbursementService | transferEquityContributionAmount | Equity Contribution Amount: {} | Principle Loan Amount: {} | Total Amount '{}' deducted successfully from customer's primary account '{}' and Credited to account '{}'.", equityAmount.setScale(2, RoundingMode.CEILING),
                        totalDisbursementAmount.subtract(equityAmount).setScale(2, RoundingMode.CEILING),
                        totalDisbursementAmount.setScale(2, RoundingMode.CEILING),loanRequest.getAcctNo(),loanRequest.getOtherAcctNo());

            } catch (Exception exception) {
                log.error("Exception occurred: Exception details " + exception.getLocalizedMessage());
                throw new InternalErrorException(exception.getLocalizedMessage());
            }
        }
        return journalResponse;
    }

    private ResponseEntity<JournalStatusCheckDto> statusCheck(String requestId) {
        ResponseEntity<JournalStatusCheckDto> response = null;
        try {
            String url = String.format("%s?RequestId=%s", journalConfig.getJournalPostingQueryUrl(), requestId);
            log.info("Status check URL: {} ", url);
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> requestEntity = new HttpEntity<>("", headers);
            response = restTemplate.exchange(url, HttpMethod.GET, requestEntity, JournalStatusCheckDto.class);
            log.info("Response for Status check| Request Id:: {} | Response:: {} ", requestId,
                    objectMapper.writeValueAsString(response));
        } catch (Exception e) {
            log.error("Exception in Status Check | Request Id: {} | {}", requestId, e);
        }
        return response;
    }


    /**
     * Processes the disbursement with journal posting in the new order (charges first, then principal)
     */
    private void processDisbursementWithJournalPosting(
            LoanRequestModel loanRequest, Collection<LoanTranchModel> tranches,
            Map<String, String> loanMap, AuditMetaInfoDto auditMetaInfoDto,
            DisbursementData data) throws Exception {

        if (data.getUpdatedTranchModels().isEmpty()) {
            log.info("LoanDisbursementService | processDisbursementWithJournalPosting | No tranches to disburse");
            return;
        }

        String txnValueDate = getUTCDateTimeStamp();
        if (InterestValueEffectiveDateEnum.SCHEDULED_DATE.equals(loanRequest.getInterestValueEffectiveDate()) &&
                loanRequest.getInterestValueScheduledDate() != null) {
            txnValueDate = getUTCDateTimeStamp(loanRequest.getInterestValueScheduledDate());
        }

        JournalResponseStatus journalStatusResponse = null;
        String customerJournalRequestString = null;

        try {
            // STEP 1: First post charges and taxes journal if they exist
            if (!data.getChargeAndTaxCreditEntries().isEmpty() && !data.getChargeAndTaxDebitEntries().isEmpty()) {
                TransactionJournalDto chargesJournalDto = buildTransactionJournalDto(
                        loanRequest, txnValueDate,
                        data.getChargeAndTaxCreditEntries(), data.getChargeAndTaxDebitEntries());

                // Post charges and taxes journal
                journalStatusResponse = postJournalEntry(chargesJournalDto);

                customerJournalRequestString = objectMapper.writeValueAsString(chargesJournalDto);
                saveJournalPostingRequest(chargesJournalDto, journalStatusResponse,customerJournalRequestString,
                        "charges", journalStatusResponse.getTransactionId());

                if (journalStatusResponse == null || !journalStatusResponse.is_posting_success()) {
                    String errorMessage = journalStatusResponse != null ?
                            journalStatusResponse.getError_message() : "No response from journal service";
                    log.error("LoanDisbursementService | processDisbursementWithJournalPosting | Charges and taxes journal posting failed: {}", errorMessage);

                    //Status check
                    JournalPostingModel journalPostingModel = journalPostingRepository.findByRequestId(chargesJournalDto.getRequestId())
                            .orElseThrow(()-> new BadRequestException("No journal posting with this request on the table"));
                    ResponseEntity<JournalStatusCheckDto> journalStatusCheckDto  = statusCheck(journalPostingModel.getRequestId());
                    if (journalStatusCheckDto != null && Objects.requireNonNull(journalStatusCheckDto.getBody()).isSuccess()
                            && journalStatusCheckDto.getBody().getResponseCode().equals("000")) {
                        log.info("LoanDisbursementService | processDisbursementWithJournalPosting | Charges and taxes journal posted successfully with transaction ID: {}",
                                journalStatusResponse.getTransactionId());
                    }else{
                        throw new InternalErrorException("Disbursement Failed. Charges and taxes journal posting failed: " + errorMessage);
                    }

                }
                data.getSuccessfulJournalTransactionIds().add(journalStatusResponse.getTransactionId());

            }

            // STEP 2: Now post principal disbursement journal
            TransactionJournalDto principalJournalDto = buildTransactionJournalDto(
                    loanRequest, txnValueDate,
                    data.getPrincipalDisbursementCreditEntries(), data.getPrincipalDisbursementDebitEntries());

            customerJournalRequestString = objectMapper.writeValueAsString(principalJournalDto);
            assert journalStatusResponse != null;
            saveJournalPostingRequest(principalJournalDto, journalStatusResponse,customerJournalRequestString,
                    "principal", journalStatusResponse.getTransactionId());

            journalStatusResponse = postJournalEntry(principalJournalDto);

            if (journalStatusResponse == null || !journalStatusResponse.is_posting_success()) {
                String errorMessage = journalStatusResponse != null ?
                        journalStatusResponse.getError_message() : "No response from journal service";
                log.error("LoanDisbursementService | processDisbursementWithJournalPosting | Principal disbursement journal posting failed: {}", errorMessage);

                //Status check
                JournalPostingModel journalPostingModel = journalPostingRepository.findByRequestId(principalJournalDto.getRequestId())
                        .orElseThrow(()-> new BadRequestException("No journal posting with this request on the table"));
                ResponseEntity<JournalStatusCheckDto> journalStatusCheckDto  = statusCheck(journalPostingModel.getRequestId());
                if (journalStatusCheckDto != null && Objects.requireNonNull(journalStatusCheckDto.getBody()).isSuccess()
                        && journalStatusCheckDto.getBody().getResponseCode().equals("000")) {

                    assert journalStatusResponse != null;
                    log.info("LoanDisbursementService | processDisbursementWithJournalPosting | Charges and taxes journal posted successfully with transaction ID: {}",
                            journalStatusResponse.getTransactionId());
                }else{
                    throw new InternalErrorException("Disbursement Failed. Principal disbursement journal posting failed: " + errorMessage);
                }

                // Reverse any successful journal postings
                reverseAllJournalTransactions(data.getSuccessfulJournalTransactionIds());

            }

            data.getSuccessfulJournalTransactionIds().add(journalStatusResponse.getTransactionId());
            log.info("LoanDisbursementService | processDisbursementWithJournalPosting | Principal disbursement journal posted successfully with transaction ID: {}",
                    journalStatusResponse.getTransactionId());

            // STEP 3: Handle equity contribution if needed
            if (data.isEquityContributionSufficientlyFunded()
                    && loanRequest.isEquityContributionRequired()
                    && (loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.ACCOUNT_INFORMATION_OF_ANY_OTHER_CUSTOMER) ||
                    loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.SUSPENSE_ACCOUNT))) {

                log.info("LoanDisbursementService | processDisbursementWithJournalPosting | TRANSFER THE PRINCIPAL LOAN AMOUNT TO CUSTOMER'S OTHER ACCOUNT");
                journalStatusResponse = transferEquityContributionAndPrincipalAmountToCustomerOtherAccount(
                        loanRequest, data.getChargeAndTaxCreditEntries(), data.getChargeAndTaxDebitEntries(),
                        data.getEquityContributionModels());

                if (journalStatusResponse == null || !journalStatusResponse.is_posting_success()) {
                    String errorMessage = journalStatusResponse != null ?
                            journalStatusResponse.getError_message() : "No response from journal service";
                    log.error("LoanDisbursementService | processDisbursementWithJournalPosting | Equity contribution transfer failed: {}", errorMessage);

                    // Reverse any successful journal postings
                    reverseAllJournalTransactions(data.getSuccessfulJournalTransactionIds());

                    throw new InternalErrorException("Disbursement Failed. Equity contribution transfer failed: " + errorMessage);
                }

                data.getSuccessfulJournalTransactionIds().add(journalStatusResponse.getTransactionId());
                log.info("LoanDisbursementService | processDisbursementWithJournalPosting | Equity contribution transfer completed successfully with transaction ID: {}",
                        journalStatusResponse.getTransactionId());
            }

            // STEP 4: Persist loan updates if all journal postings are successful
            persistLoanUpdates(loanRequest, tranches, loanMap, auditMetaInfoDto,
                    data.getUpdatedTranchModels(), journalStatusResponse,
                    customerJournalRequestString, data.getEquityContributionModels(),
                    data.getChargeAndTaxModels());

            log.info("LoanDisbursementService | processDisbursementWithJournalPosting | Loan disbursement completed successfully");

        } catch (Exception e) {
            // Reverse any successful journal postings
            reverseAllJournalTransactions(data.getSuccessfulJournalTransactionIds());

            // Update consumed portfolio limit
            updateConsumedPortfolioLimit(modelMapper.map(loanRequest, LoanDto.class), consumedPortfolioRepo);

            throw e;
        }
    }

    public void journalReversal(final String transactionId) {

        UserProfileDto userProfileDto = getCurrentUserProfile();
        String errors = null;
        int max_retries = 3;
        int retryCount = 0;
        Boolean isSuccess = Boolean.FALSE;
        String token = CommonUtil.getCurrentUserToken();
        Map<Integer, String> retrySequenceMap = Map.of(
                1,"1st",
                2,"2nd & last");
        try {

            JournalTransactionReversalDto journalReversalPayload = JournalTransactionReversalDto.builder()
                    .transactionId(transactionId)
                    .modifiedBy(userProfileDto.getUsername() != null ? userProfileDto.getUsername() : (userProfileDto.getFirstname() + " "+ userProfileDto.getLastname()))
                    .build();
            log.info("LoanDisbursementService | journalReversal | initiating journal reversal for transaction [transactionId = {}]", transactionId);
            String isSuccessLabel;
            JsonNode journalResponseNode = null;
            ResponseEntity<String> journalResponse = null;

            while ((retryCount < max_retries) &&  !isSuccess) {
                if (retryCount > 0) {
                    log.info("LoanDisbursementService | journalReversal | {} retry", retrySequenceMap.getOrDefault(retryCount, "1st"));
                }

                journalResponse = journalTransactionReversalClient.reverseJournalTransaction(journalReversalPayload, token);
                log.info("LoanDisbursementService | journalReversal | journal response: {}", journalResponse.getBody());
                journalResponseNode = getJsonNode(journalResponse);
                isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
                if (!journalResponseNode.get(isSuccessLabel).asBoolean()) {
                    log.error("LoanDisbursementService | journalReversal | journal transaction reversal failed for transaction [transactionId={}} | response Message Body: {}",
                            transactionId, journalResponse.getBody());
                } else {
                    isSuccess = Boolean.TRUE;
                    log.info("LoanDisbursementService | journalReversal | journal transaction {} successfully reversed Success code: {} Response Message Body: {}",
                            transactionId, journalResponse.getStatusCode(), journalResponse.getBody());
                }
                retryCount++;
            }
        } catch (Exception exception) {
            log.error("An error occurred while trying to reverse transaction: Exception details: {}", exception.getLocalizedMessage());
        }
    }



    /**
     * Reverses all journal transactions in the list
     */
    private void reverseAllJournalTransactions(List<String> transactionIds) {
        if (transactionIds != null && !transactionIds.isEmpty()) {
            for (String transactionId : transactionIds) {
                try {
                    journalReversal(transactionId);
                    log.info("LoanDisbursementService | reverseAllJournalTransactions | Reversed journal transaction: {}", transactionId);
                } catch (Exception e) {
                    log.error("LoanDisbursementService | reverseAllJournalTransactions | Failed to reverse journal transaction {}: {}",
                            transactionId, e.getMessage());
                }
            }
        }
    }

    /**
     * Handles exceptions during disbursement
     */
    private void handleDisbursementException(Exception exception, LoanRequestModel loanRequest,
                                             List<String> successfulJournalTransactionIds) {
        // Reverse any successful journal postings
        reverseAllJournalTransactions(successfulJournalTransactionIds);

        // Update loan account if not a placement loan
        if (!loanRequest.isPlacement()) {
            loanRequest.setLoanAccount(null);
            loanRequestRepository.save(loanRequest);
        }

        // Log the error
        log.error("LoanDisbursementService | handleDisbursementException | Loan disbursement error: ", exception);

        // Throw internal error exception
        throw new InternalErrorException(exception.getMessage());
    }

    private static LocalDate getLocalDate(Timestamp timestamp){

        return timestamp == null ? null : timestamp.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }
}
