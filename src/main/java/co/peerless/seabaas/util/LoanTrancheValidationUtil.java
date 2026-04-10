package co.peerless.seabaas.util;

import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.TrancheRepaymentStrategy;
import co.peerless.seabaas.exceptions.BadRequestException;
import org.apache.commons.collections4.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class LoanTrancheValidationUtil {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal PERCENTAGE_TOLERANCE = new BigDecimal("1.00");
    private static final int PERCENTAGE_SCALE = 2;

    public static void validateAndNormalizeLoanBookingTranches(LoanDto loan, LocalDate businessDate) {
        if (loan == null) {
            throw new BadRequestException("Loan payload cannot be null");
        }

        if (!loan.isTranchedDisbursementEnabled()) {
            validateWhenTrancheDisabled(loan);
            return;
        }

        validateWhenTrancheEnabled(loan, businessDate);
    }

    private static void validateWhenTrancheDisabled(LoanDto loan) {
        if (CollectionUtils.isNotEmpty(loan.getDisbursementTranches())) {
            throw new BadRequestException("Disbursement tranches should not be supplied when tranche disbursement is disabled");
        }
    }

    private static void validateWhenTrancheEnabled(LoanDto loan, LocalDate businessDate) {
        if (loan.getPrincipal() == null || loan.getPrincipal().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Principal must be greater than zero when tranche disbursement is enabled");
        }

        if (CollectionUtils.isEmpty(loan.getDisbursementTranches())) {
            throw new BadRequestException("At least one tranche must be provided when tranche disbursement is enabled");
        }

        if (!DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE.equals(loan.getDisburseMethod())) {
            throw new BadRequestException(
                    "Disbursement method must be SCHEDULED_DISBURSEMENT_DATE when disbursement tranches are supplied"
            );
        }

        if (loan.getTrancheRepaymentStrategy() == null) {
            throw new BadRequestException("Tranche repayment strategy is required when tranche disbursement is enabled");
        }

        if (!Arrays.asList(TrancheRepaymentStrategy.values()).contains(loan.getTrancheRepaymentStrategy())) {
            throw new BadRequestException("Invalid tranche repayment strategy supplied");
        }

        List<LoanDto.DisbursementTranche> tranches = new ArrayList<>(loan.getDisbursementTranches());
        tranches.sort(Comparator.comparing(LoanDto.DisbursementTranche::getTranchId));

        validateTrancheIds(tranches);
        validateTrancheDates(tranches, businessDate, loan.getTenorValue(), loan.getTenorPeriod());
        validateTrancheAmountsAndNormalizePercentages(tranches, loan.getPrincipal());
    }

    private static void validateTrancheIds(List<LoanDto.DisbursementTranche> tranches) {
        Set<Integer> ids = new HashSet<>();

        for (int i = 0; i < tranches.size(); i++) {
            LoanDto.DisbursementTranche tranche = tranches.get(i);

            if (tranche.getTranchId() == null) {
                throw new BadRequestException(String.format("Tranche id is required for tranche at position %d", i + 1));
            }

            if (tranche.getTranchId() <= 0) {
                throw new BadRequestException(String.format(
                        "Tranche id must be greater than zero for tranche %s", tranche.getTranchId()));
            }

            if (!ids.add(tranche.getTranchId())) {
                throw new BadRequestException(String.format(
                        "Duplicate tranche id supplied: %s", tranche.getTranchId()));
            }
        }

        List<Integer> sortedIds = new ArrayList<>(ids);
        sortedIds.sort(Integer::compareTo);

        for (int i = 0; i < sortedIds.size(); i++) {
            int expected = i + 1;
            if (!sortedIds.get(i).equals(expected)) {
                throw new BadRequestException("Tranche ids must be sequential starting from 1");
            }
        }
    }

    private static void validateTrancheDates(
            List<LoanDto.DisbursementTranche> tranches,
            LocalDate businessDate,
            Integer tenorValue,
            LoanTenorPeriod tenorPeriod
    ) {
        LocalDate previousDate = null;
        LocalDateTime firstTrancheDateTime = null;
        LocalDateTime lastTrancheDateTime = null;

        for (LoanDto.DisbursementTranche tranche : tranches) {
            if (tranche.getScheduledDisbursementDate() == null) {
                throw new BadRequestException(String.format(
                        "Scheduled disbursement date is required for tranche %s", tranche.getTranchId()));
            }

            LocalDate trancheDate = toLocalDate(tranche.getScheduledDisbursementDate());

            if (trancheDate.isBefore(businessDate)) {
                throw new BadRequestException(String.format(
                        "Scheduled disbursement date for tranche %s cannot be before business date",
                        tranche.getTranchId()));
            }

            if (previousDate != null && trancheDate.isBefore(previousDate)) {
                throw new BadRequestException("Tranche scheduled disbursement dates must be in chronological order");
            }

            previousDate = trancheDate;

            LocalDateTime trancheDateTime = toLocalDateTime(tranche.getScheduledDisbursementDate());
            if (firstTrancheDateTime == null) {
                firstTrancheDateTime = trancheDateTime;
            }
            lastTrancheDateTime = trancheDateTime;
        }

        if (firstTrancheDateTime == null || lastTrancheDateTime == null) {
            return;
        }

        if (tenorValue == null || tenorValue <= 0) {
            throw new BadRequestException("Tenor value must be greater than zero when tranche disbursement is enabled");
        }

        if (tenorPeriod == null) {
            throw new BadRequestException("Tenor period is required when tranche disbursement is enabled");
        }

        LocalDateTime latestAllowedLastTrancheDate = addTenor(firstTrancheDateTime, tenorValue, tenorPeriod);
        if (lastTrancheDateTime.isAfter(latestAllowedLastTrancheDate)) {
            throw new BadRequestException(String.format(
                    "Last tranche scheduled disbursement date cannot exceed the loan tenor. FirstTrancheDate=%s, MaxAllowedLastTrancheDate=%s, LastTrancheDate=%s",
                    firstTrancheDateTime.toLocalDate(),
                    latestAllowedLastTrancheDate.toLocalDate(),
                    lastTrancheDateTime.toLocalDate()
            ));
        }
    }

    private static void validateTrancheAmountsAndNormalizePercentages(
            List<LoanDto.DisbursementTranche> tranches,
            BigDecimal principal
    ) {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal cumulativePercentage = BigDecimal.ZERO;

        for (int i = 0; i < tranches.size(); i++) {
            LoanDto.DisbursementTranche tranche = tranches.get(i);

            if (tranche.getAmount() == null) {
                throw new BadRequestException(String.format(
                        "Amount is required for tranche %s", tranche.getTranchId()));
            }

            if (tranche.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BadRequestException(String.format(
                        "Amount must be greater than zero for tranche %s", tranche.getTranchId()));
            }

            if (tranche.getAmount().compareTo(principal) > 0) {
                throw new BadRequestException(String.format(
                        "Amount for tranche %s cannot exceed the approved principal", tranche.getTranchId()));
            }

            total = total.add(tranche.getAmount());

            BigDecimal derivedPercentage;
            if (i < tranches.size() - 1) {
                derivedPercentage = tranche.getAmount()
                        .multiply(ONE_HUNDRED)
                        .divide(principal, PERCENTAGE_SCALE, RoundingMode.HALF_UP);
                cumulativePercentage = cumulativePercentage.add(derivedPercentage);
            } else {
                // last tranche absorbs rounding remainder so total always lands on 100%
                derivedPercentage = ONE_HUNDRED.subtract(cumulativePercentage)
                        .setScale(PERCENTAGE_SCALE, RoundingMode.HALF_UP);
            }

            // normalize payload to backend truth without losing the exact 100.00 total.
            tranche.setPercentage(derivedPercentage.setScale(PERCENTAGE_SCALE, RoundingMode.HALF_UP));
        }

        if (total.compareTo(principal) != 0) {
            throw new BadRequestException(String.format(
                    "Total of all tranche amounts must equal the approved principal. Principal=%s, TotalTranches=%s",
                    principal, total));
        }
    }


    private static LocalDate toLocalDate(Timestamp timestamp) {
        return timestamp.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    private static LocalDateTime addTenor(LocalDateTime startDate, Integer tenorValue, LoanTenorPeriod tenorPeriod) {
        return switch (tenorPeriod) {
            case HOURS -> startDate.plusHours(tenorValue);
            case DAYS -> startDate.plusDays(tenorValue);
            case WEEKS -> startDate.plusWeeks(tenorValue);
            case MONTHS -> startDate.plusMonths(tenorValue);
            case YEARS -> startDate.plusYears(tenorValue);
        };
    }
}
