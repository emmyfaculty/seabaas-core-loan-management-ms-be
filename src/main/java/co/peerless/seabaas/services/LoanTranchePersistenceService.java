package co.peerless.seabaas.services;

import co.peerless.seabaas.client.tax.TaxDetailRetriever;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.ChargeValue;
import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.dto.request.ChargeApplicableTaxDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDto;
import co.peerless.seabaas.dto.response.ChargeResponseDto;
import co.peerless.seabaas.dto.response.TaxResponseBodyDto;
import co.peerless.seabaas.enums.ChargeType;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.Constants;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static co.peerless.seabaas.util.CommonUtil.DECIMAL_RESOLUTION;
import static co.peerless.seabaas.util.CommonUtil.getCurrentUserProfile;
import static co.peerless.seabaas.util.CommonUtil.prependBearerToAccessToken;
import static co.peerless.seabaas.util.Constants.COMPARE_CHARGE_TYPE;
import static co.peerless.seabaas.util.Constants.COMPARE_TAX_TYPE;
import static co.peerless.seabaas.util.Constants.FIXED_CHARGE_TYPE;
import static co.peerless.seabaas.util.Constants.FIXED_TAX_TYPE;
import static co.peerless.seabaas.util.Constants.VARIABLE_CHARGE_TYPE;
import static co.peerless.seabaas.util.Constants.VARIABLE_TAX_TYPE;

@Service
@Slf4j
@RequiredArgsConstructor
public class LoanTranchePersistenceService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final LoanTranchRepository loanTranchRepository;
    private final ObjectMapper objectMapper;
    private final TaxDetailRetriever taxDetailRetriever;

    @Transactional
    public void formulateAndPersistTranches(RequestBodyWrapperDto request, LoanRequestModel loanRequest) {
        if (!shouldPersistTranches(request, loanRequest)) {
            log.info("Tranches are not persisted. Returning...");
            return;
        }

        Collection<LoanTranchModel> trancheModels = formulateLoanTranchModels(request, loanRequest);
        if (CollectionUtils.isNotEmpty(trancheModels)) {
            loanTranchRepository.saveAll(trancheModels);
            log.info("Persisted {} tranche record(s) for loan request [{}]",
                    trancheModels.size(), loanRequest.getRequestId());
        }
    }

    public Collection<LoanTranchModel> formulateLoanTranchModels(RequestBodyWrapperDto request, LoanRequestModel loanRequest) {
        List<LoanTranchModel> trancheModels = new ArrayList<>();
        UserProfileDto userProfile = getCurrentUserProfile();
        var disbursementMethod = request != null && request.getLoan() != null && request.getLoan().getDisburseMethod() != null
                ? request.getLoan().getDisburseMethod()
                : loanRequest.getDisburseMethod();

        for (LoanDto.DisbursementTranche tranche : request.getLoan().getDisbursementTranches()) {
            LoanTranchModel trancheModel = new LoanTranchModel();

            trancheModel.setRequestId(loanRequest.getRequestId());
            trancheModel.setLoanId(null);

            trancheModel.setTranchId(tranche.getTranchId());
            trancheModel.setAmount(tranche.getAmount());
            trancheModel.setPercentage(tranche.getPercentage());

            trancheModel.setApplicableTranchMethod(loanRequest.getApplicableTranchMethod());
            trancheModel.setDisburseMethod(disbursementMethod);

            trancheModel.setScheduledDisbursementDate(
                    tranche.getScheduledDisbursementDate() != null
                            ? tranche.getScheduledDisbursementDate().toLocalDateTime()
                            : null
            );

            trancheModel.setTranchFrequency(tranche.getTrancheFrequency());
            trancheModel.setTranchTenorValue(tranche.getTrancheTenorValue());
            trancheModel.setTranchTenorPeriod(tranche.getTrancheTenorPeriod());
            trancheModel.setCustomTranchIntervalValue(tranche.getCustomTrancheIntervalValue());
            trancheModel.setCustomTranchIntervalPeriod(tranche.getCustomTrancheIntervalPeriod());

            trancheModel.setTranchStatus(LoanStatus.PENDING_APPROVAL);
            trancheModel.setDisbursementStatus(DisbursementStatusEnum.PENDING);
            trancheModel.setDisbursed(false);
            trancheModel.setTransactionReversed(false);

            trancheModel.setAllocatedChargeAmount(ZERO);
            trancheModel.setAllocatedTaxAmount(ZERO);
            trancheModel.setTotalDeductionAmount(ZERO);
            trancheModel.setChargeTaxAllocationBody("[]");

            trancheModel.setCreatedBy(resolveCreatedBy(userProfile));
            trancheModel.setCreatedById(userProfile.getId());
            trancheModel.setDateCreated(LocalDateTime.now());

            trancheModels.add(trancheModel);
        }

        return trancheModels;
    }

    /**
     * Reuses the persisted tranche rows and updates them with charge/tax allocation snapshot.
     * Call this AFTER:
     *  1. loan request has been saved
     *  2. tranches have been saved
     *  3. charges have been persisted and ChargeResponseDto list returned
     */
    @Transactional
    public void allocateAndPersistChargeTaxSnapshots(LoanRequestModel loanRequest,
                                                     List<ChargeResponseDto> persistedCharges) throws JsonProcessingException {
        if (loanRequest == null || loanRequest.getRequestId() == null) {
            return;
        }

        List<LoanTranchModel> persistedTranches =
                loanTranchRepository.findAllByRequestIdOrderByTranchIdAsc(loanRequest.getRequestId());
        log.info("Persisted Tranches: {}", objectMapper.writeValueAsString(persistedTranches));

        if (CollectionUtils.isEmpty(persistedTranches) || CollectionUtils.isEmpty(persistedCharges)) {
            log.info("No persisted tranches or charges found for request [{}]. Skipping tranche charge allocation.",
                    loanRequest.getRequestId());
            return;
        }

        String token = prependBearerToAccessToken(CommonUtil.getCurrentUserToken());
        BigDecimal totalTrancheAmount = persistedTranches.stream()
                .map(LoanTranchModel::getAmount)
                .filter(amount -> amount != null && amount.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalTrancheAmount.compareTo(BigDecimal.ZERO) <= 0) {
            log.info("Total tranche amount is zero for request [{}]. Skipping tranche charge allocation.",
                    loanRequest.getRequestId());
            return;
        }

        List<ChargeDistribution> chargeDistributions = new ArrayList<>();
        BigDecimal overallChargeTotal = ZERO;
        BigDecimal overallTaxTotal = ZERO;

        for (ChargeResponseDto charge : persistedCharges) {
            BigDecimal totalChargeForRequest =
                    calculateTotalPayableChargesOnAmount(charge.getCharge_value(), totalTrancheAmount);
            BigDecimal totalTaxForRequest =
                    calculateTotalTaxForCharge(charge.getChargeApplicableTaxArray(), totalChargeForRequest, token);

            chargeDistributions.add(new ChargeDistribution(
                    charge,
                    allocateAcrossTranches(totalChargeForRequest, persistedTranches, totalTrancheAmount),
                    allocateAcrossTranches(totalTaxForRequest, persistedTranches, totalTrancheAmount)
            ));

            overallChargeTotal = overallChargeTotal.add(totalChargeForRequest);
            overallTaxTotal = overallTaxTotal.add(totalTaxForRequest);
        }

        BigDecimal overallDeductionTotal = scale(overallChargeTotal.add(overallTaxTotal));

        for (int trancheIndex = 0; trancheIndex < persistedTranches.size(); trancheIndex++) {
            LoanTranchModel tranche = persistedTranches.get(trancheIndex);
            List<TrancheChargeTaxAllocationSnapshot> snapshots = new ArrayList<>();
            BigDecimal totalCharge = ZERO;
            BigDecimal totalTax = ZERO;

            for (ChargeDistribution chargeDistribution : chargeDistributions) {
                BigDecimal trancheChargeAmount = chargeDistribution.allocatedCharges().get(trancheIndex);
                BigDecimal trancheTaxAmount = chargeDistribution.allocatedTaxes().get(trancheIndex);

                TrancheChargeTaxAllocationSnapshot snapshot = TrancheChargeTaxAllocationSnapshot.builder()
                        .chargeId(chargeDistribution.charge().getChargeId())
                        .chargeName(chargeDistribution.charge().getName())
                        .tranchId(tranche.getTranchId())
                        .trancheAmount(tranche.getAmount())
                        .allocatedChargeAmount(scale(trancheChargeAmount))
                        .allocatedTaxAmount(scale(trancheTaxAmount))
                        .totalAllocatedAmount(scale(trancheChargeAmount.add(trancheTaxAmount)))
                        .build();

                snapshots.add(snapshot);
                totalCharge = totalCharge.add(trancheChargeAmount);
                totalTax = totalTax.add(trancheTaxAmount);
            }

            tranche.setAllocatedChargeAmount(scale(totalCharge));
            tranche.setAllocatedTaxAmount(scale(totalTax));
            tranche.setTotalDeductionAmount(overallDeductionTotal);

            try {
                tranche.setChargeTaxAllocationBody(objectMapper.writeValueAsString(snapshots));
            } catch (Exception e) {
                throw new InternalErrorException("Unable to serialize tranche charge allocation snapshot: " + e.getMessage());
            }

            tranche.setLastModifiedDate(LocalDateTime.now());
            UserProfileDto user = getCurrentUserProfile();
            if (user != null) {
                tranche.setLastModifiedBy(resolveCreatedBy(user));
                tranche.setLastModifiedById(user.getId());
            }

            loanTranchRepository.save(tranche);
        }

        log.info("Charge/tax allocation snapshots persisted successfully for loan request [{}]",
                loanRequest.getRequestId());
    }

    private boolean shouldPersistTranches(RequestBodyWrapperDto request, LoanRequestModel loanRequest) {
        if (request == null || request.getLoan() == null || loanRequest == null) {
            return false;
        }

        if (!request.getLoan().isTranchedDisbursementEnabled()) {
            return false;
        }

        return CollectionUtils.isNotEmpty(request.getLoan().getDisbursementTranches());
    }

    private String resolveCreatedBy(UserProfileDto userProfile) {
        if (userProfile == null) {
            return Constants.SYSTEM_NAME;
        }

        if (userProfile.getUsername() != null && !userProfile.getUsername().isBlank()) {
            return userProfile.getUsername();
        }

        String firstName = userProfile.getFirstname() == null ? "" : userProfile.getFirstname().trim();
        String lastName = userProfile.getLastname() == null ? "" : userProfile.getLastname().trim();
        String fullName = (firstName + " " + lastName).trim();

        return fullName.isBlank() ? Constants.SYSTEM_NAME : fullName;
    }

    private BigDecimal calculateTotalTaxForCharge(List<ChargeApplicableTaxDto> taxDtos,
                                                  BigDecimal chargeAmount,
                                                  String bearerToken) {
        if (CollectionUtils.isEmpty(taxDtos) || chargeAmount == null || chargeAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO;
        }

        BigDecimal totalTax = ZERO;

        for (ChargeApplicableTaxDto taxDto : taxDtos) {
            if (taxDto == null || taxDto.getTaxId() == null) {
                continue;
            }

            TaxResponseBodyDto taxResponse =
                    taxDetailRetriever.retrieveTaxDetails(taxDto.getTaxId().toString(), bearerToken);

            if (taxResponse == null || taxResponse.getData() == null || CollectionUtils.isEmpty(taxResponse.getData().getTax_values())) {
                continue;
            }

            totalTax = totalTax.add(
                    calculateTotalPayableTaxChargeOnAmount(
                            taxResponse.getData().getTax_values(),
                            chargeAmount
                    )
            );
        }

        return scale(totalTax);
    }

    private BigDecimal calculateTotalPayableChargesOnAmount(Collection<ChargeValue> chargeValues, BigDecimal baseAmount) {
        if (CollectionUtils.isEmpty(chargeValues) || baseAmount == null || baseAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO;
        }

        BigDecimal totalCharge = ZERO;

        for (ChargeValue chargeValue : chargeValues) {
            if (chargeValue == null || chargeValue.getCharge_type() == null) {
                continue;
            }

            String chargeType = normalizeChargeType(chargeValue.getCharge_type());
            ChargeType applicableAmountType = chargeValue.getCharge_amount_type();
            BigDecimal chargeAmount = chargeValue.getCharge_amount() != null
                    ? new BigDecimal(String.valueOf(chargeValue.getCharge_amount()))
                    : BigDecimal.ZERO;

            switch (chargeType) {
                case FIXED_CHARGE_TYPE -> {
                    BigDecimal intervalValue = chargeValue.getCharge_interval_value() != null
                            ? chargeValue.getCharge_interval_value()
                            : BigDecimal.ZERO;

                    if (ChargeType.Percent.equals(applicableAmountType)) {
                        BigDecimal percentage = chargeAmount.divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                        if (chargeValue.isCharge_interval() && intervalValue.compareTo(BigDecimal.ZERO) > 0) {
                            int totalIntervals = baseAmount.divide(intervalValue, 3, RoundingMode.HALF_DOWN).intValue();
                            BigDecimal intervalCharge = intervalValue.multiply(percentage);
                            totalCharge = totalCharge.add(intervalCharge.multiply(BigDecimal.valueOf(totalIntervals)));
                        } else {
                            totalCharge = totalCharge.add(baseAmount.multiply(percentage));
                        }
                    } else {
                        if (chargeValue.isCharge_interval() && intervalValue.compareTo(BigDecimal.ZERO) > 0) {
                            int totalIntervals = baseAmount.divide(intervalValue, 3, RoundingMode.HALF_DOWN).intValue();
                            totalCharge = totalCharge.add(chargeAmount.multiply(BigDecimal.valueOf(totalIntervals)));
                        } else {
                            totalCharge = totalCharge.add(chargeAmount);
                        }
                    }
                }
                case VARIABLE_CHARGE_TYPE -> {
                    BigDecimal minimum = chargeValue.getMinimum_transaction_value() != null
                            ? chargeValue.getMinimum_transaction_value()
                            : BigDecimal.ZERO;
                    BigDecimal maximum = chargeValue.getMaximum_transaction_value() != null
                            ? chargeValue.getMaximum_transaction_value()
                            : BigDecimal.ZERO;
                    BigDecimal intervalValue = chargeValue.getCharge_interval_value() != null
                            ? chargeValue.getCharge_interval_value()
                            : BigDecimal.ZERO;

                    if (baseAmount.compareTo(minimum) <= 0) {
                        continue;
                    }

                    boolean withinRange = baseAmount.compareTo(minimum) > 0 &&
                            (maximum.compareTo(BigDecimal.ZERO) == 0 || baseAmount.compareTo(maximum) < 0);

                    BigDecimal totalIntervals = BigDecimal.ZERO;
                    if (intervalValue.compareTo(BigDecimal.ZERO) > 0 && maximum.compareTo(minimum) > 0) {
                        totalIntervals = maximum.subtract(minimum)
                                .divide(intervalValue, DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    }

                    if (withinRange && intervalValue.compareTo(BigDecimal.ZERO) > 0) {
                        totalIntervals = baseAmount.subtract(minimum)
                                .divide(intervalValue, DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    }

                    if (ChargeType.Percent.equals(applicableAmountType)) {
                        BigDecimal percentage = chargeAmount.divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(minimum.multiply(percentage).multiply(totalIntervals));
                        } else {
                            BigDecimal chargeBase = maximum.compareTo(BigDecimal.ZERO) > 0
                                    ? maximum.subtract(minimum)
                                    : baseAmount.subtract(minimum);
                            totalCharge = totalCharge.add(percentage.multiply(chargeBase));
                        }
                    } else {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(chargeAmount.multiply(totalIntervals));
                        } else {
                            totalCharge = totalCharge.add(chargeAmount);
                        }
                    }
                }
                case COMPARE_CHARGE_TYPE -> {
                    BigDecimal comparePercent = chargeValue.getCompare_charge_percentage_value() != null
                            ? chargeValue.getCompare_charge_percentage_value()
                            : BigDecimal.ZERO;
                    BigDecimal compareCurrency = chargeValue.getCompare_charge_currency_value() != null
                            ? chargeValue.getCompare_charge_currency_value()
                            : BigDecimal.ZERO;

                    BigDecimal computedPercentageCharge = baseAmount.multiply(
                            comparePercent.divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP)
                    );

                    if ("largest".equalsIgnoreCase(chargeValue.getCompare_charge_parameter())) {
                        totalCharge = totalCharge.add(computedPercentageCharge.max(compareCurrency));
                    } else {
                        totalCharge = totalCharge.add(computedPercentageCharge.min(compareCurrency));
                    }
                }
                default -> {
                }
            }
        }

        return scale(totalCharge);
    }

    private BigDecimal calculateTotalPayableTaxChargeOnAmount(
            Collection<TaxResponseBodyDto.TaxData.TaxValue> taxValues,
            BigDecimal baseAmount
    ) {
        if (CollectionUtils.isEmpty(taxValues) || baseAmount == null || baseAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO;
        }

        BigDecimal totalTax = ZERO;

        for (TaxResponseBodyDto.TaxData.TaxValue taxValue : taxValues) {
            if (taxValue == null || taxValue.getTax_type() == null || taxValue.getTax_amount() == null) {
                continue;
            }

            String taxType = normalizeTaxType(taxValue.getTax_type());
            ChargeType amountType = taxValue.getTax_amount_type();
            BigDecimal taxAmount = new BigDecimal(taxValue.getTax_amount());

            switch (taxType) {
                case FIXED_TAX_TYPE -> {
                    BigDecimal intervalValue = taxValue.getTax_interval_value() != null
                            ? new BigDecimal(taxValue.getTax_interval_value())
                            : BigDecimal.ZERO;

                    if (ChargeType.Percent.equals(amountType)) {
                        BigDecimal percentage = taxAmount.divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                        if (taxValue.isTax_interval() && intervalValue.compareTo(BigDecimal.ZERO) > 0) {
                            int totalIntervals = baseAmount.divide(intervalValue, 3, RoundingMode.HALF_DOWN).intValue();
                            BigDecimal intervalTax = intervalValue.multiply(percentage);
                            totalTax = totalTax.add(intervalTax.multiply(BigDecimal.valueOf(totalIntervals)));
                            totalTax = totalTax.add(baseAmount.remainder(intervalValue).multiply(percentage));
                        } else {
                            totalTax = totalTax.add(baseAmount.multiply(percentage));
                        }
                    } else {
                        if (taxValue.isTax_interval() && intervalValue.compareTo(BigDecimal.ZERO) > 0) {
                            int totalIntervals = baseAmount.divide(intervalValue, 3, RoundingMode.HALF_DOWN).intValue();
                            totalTax = totalTax.add(taxAmount.multiply(BigDecimal.valueOf(totalIntervals)));
                        } else {
                            totalTax = totalTax.add(taxAmount);
                        }
                    }
                }
                case VARIABLE_TAX_TYPE -> {
                    BigDecimal minimum = taxValue.getMinimum_transaction_value() != null
                            ? new BigDecimal(taxValue.getMinimum_transaction_value())
                            : BigDecimal.ZERO;
                    BigDecimal maximum = taxValue.getMaximum_transaction_value() != null
                            ? new BigDecimal(taxValue.getMaximum_transaction_value())
                            : BigDecimal.ZERO;
                    BigDecimal intervalValue = taxValue.getTax_interval_value() != null
                            ? new BigDecimal(taxValue.getTax_interval_value())
                            : BigDecimal.ZERO;

                    if (baseAmount.compareTo(minimum) <= 0) {
                        continue;
                    }

                    boolean withinRange = baseAmount.compareTo(minimum) > 0 && baseAmount.compareTo(maximum) < 0;

                    BigDecimal totalIntervals = BigDecimal.ZERO;
                    if (intervalValue.compareTo(BigDecimal.ZERO) > 0) {
                        if (baseAmount.compareTo(maximum) > 0) {
                            totalIntervals = maximum.subtract(minimum)
                                    .divide(intervalValue, 3, RoundingMode.HALF_DOWN);
                        } else if (withinRange) {
                            totalIntervals = baseAmount.subtract(minimum)
                                    .divide(intervalValue, 3, RoundingMode.HALF_DOWN);
                        }
                    }

                    if (ChargeType.Percent.equals(amountType)) {
                        BigDecimal percentage = taxAmount.divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);
                        if (taxValue.isTax_interval()) {
                            totalTax = totalTax.add(
                                    minimum.multiply(percentage).multiply(totalIntervals)
                            );
                        } else {
                            BigDecimal taxBase = maximum.compareTo(BigDecimal.ZERO) > 0
                                    ? maximum.subtract(minimum)
                                    : baseAmount.subtract(minimum);
                            totalTax = totalTax.add(percentage.multiply(taxBase));
                        }
                    } else {
                        if (taxValue.isTax_interval()) {
                            totalTax = totalTax.add(taxAmount.multiply(totalIntervals));
                        } else {
                            totalTax = totalTax.add(taxAmount);
                        }
                    }
                }
                case COMPARE_TAX_TYPE -> {
                    BigDecimal comparePercentage = taxValue.getCompare_tax_percentage_value() != null
                            ? new BigDecimal(taxValue.getCompare_tax_percentage_value())
                            : BigDecimal.ZERO;

                    BigDecimal computedPercentageTax = baseAmount.multiply(
                            comparePercentage.divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN)
                    );

                    totalTax = totalTax.add(computedPercentageTax.max(taxAmount));
                }
                default -> {
                }
            }
        }

        return scale(totalTax);
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    private List<BigDecimal> allocateAcrossTranches(
            BigDecimal totalAmount,
            List<LoanTranchModel> tranches,
            BigDecimal totalTrancheAmount
    ) {
        List<BigDecimal> allocations = new ArrayList<>();
        if (CollectionUtils.isEmpty(tranches)) {
            return allocations;
        }

        BigDecimal safeTotalAmount = scale(totalAmount);
        BigDecimal runningAllocated = BigDecimal.ZERO;

        for (int i = 0; i < tranches.size(); i++) {
            BigDecimal allocation;
            if (i == tranches.size() - 1) {
                allocation = safeTotalAmount.subtract(runningAllocated);
            } else {
                BigDecimal trancheAmount = tranches.get(i).getAmount() == null ? BigDecimal.ZERO : tranches.get(i).getAmount();
                allocation = safeTotalAmount
                        .multiply(trancheAmount)
                        .divide(totalTrancheAmount, 2, RoundingMode.HALF_UP);
            }

            allocation = scale(allocation.max(BigDecimal.ZERO));
            runningAllocated = runningAllocated.add(allocation);
            allocations.add(allocation);
        }

        return allocations;
    }

    private String normalizeChargeType(String chargeType) {
        if (chargeType == null) {
            return "";
        }

        String normalized = chargeType.trim().toLowerCase();
        return switch (normalized) {
            case "fixed", FIXED_CHARGE_TYPE -> FIXED_CHARGE_TYPE;
            case "variable", VARIABLE_CHARGE_TYPE -> VARIABLE_CHARGE_TYPE;
            case "compare", COMPARE_CHARGE_TYPE -> COMPARE_CHARGE_TYPE;
            default -> normalized;
        };
    }

    private String normalizeTaxType(String taxType) {
        if (taxType == null) {
            return "";
        }

        String normalized = taxType.trim().toLowerCase();
        return switch (normalized) {
            case "fixed", FIXED_TAX_TYPE -> FIXED_TAX_TYPE;
            case "variable", VARIABLE_TAX_TYPE -> VARIABLE_TAX_TYPE;
            case "compare", COMPARE_TAX_TYPE -> COMPARE_TAX_TYPE;
            default -> normalized;
        };
    }

    @lombok.Builder
    @lombok.Data
    private static class TrancheChargeTaxAllocationSnapshot {
        private UUID chargeId;
        private String chargeName;
        private Integer tranchId;
        private BigDecimal trancheAmount;
        private BigDecimal allocatedChargeAmount;
        private BigDecimal allocatedTaxAmount;
        private BigDecimal totalAllocatedAmount;
    }

    private record ChargeDistribution(
            ChargeResponseDto charge,
            List<BigDecimal> allocatedCharges,
            List<BigDecimal> allocatedTaxes
    ) {
    }
}
