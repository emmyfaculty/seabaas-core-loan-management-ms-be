package co.peerless.seabaas.util;

import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.dto.request.CustomRepaymentDateRange;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.exceptions.BadRequestException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.chrono.ChronoLocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.time.format.DateTimeFormatter;


public final class CustomDateRangeValidationUtil {

    private CustomDateRangeValidationUtil() {}

    /**
     * Validates customDateRanges in the loan payload.
     *
     * @param loanDto the loan data transfer object
     * @param isSlab whether slab pricing is enabled
     * @param businessDate the loan start date (reference date for validation)
     * @return list of validation errors (empty if valid)
     */
    public static List<String> validate(LoanDto loanDto, Boolean isSlab, LocalDate businessDate, LocalDate endDate) {
        List<String> errors = new ArrayList<>();
        if (Boolean.TRUE.equals(isSlab)) {
            if (loanDto.getRepaymentDateRange() == null || loanDto.getRepaymentDateRange().isEmpty()) {
                errors.add("Repayment dates  is required");
            }
        }
        if(loanDto.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)
                || loanDto.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET) ) {
            throw new BadRequestException("Custom repayment not allowed for " + loanDto.getRepaymentFrequency());
        }
        if(loanDto.getRepaymentStartDate() == null) {
            throw new BadRequestException("Repayment start date cannot be null");
        }
        if (loanDto.getInterestValueEffectiveDate() != null &&  loanDto.getDisburseDate() != null
                && loanDto.getInterestValueEffectiveDate().equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)
                && (loanDto.getRepaymentStartDate().isBefore(loanDto.getDisburseDate().toLocalDateTime().toLocalDate())
                || loanDto.getRepaymentStartDate().isEqual(loanDto.getDisburseDate().toLocalDateTime().toLocalDate()))) {
            throw new BadRequestException("Loan Effective date cannot be greater than or equal to loan repayment start date");
        }

        if (loanDto.getDisburseMethod() != null
                && loanDto.getDisburseMethod().equals(DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE)
                && (loanDto.getRepaymentStartDate().isBefore(loanDto.getDisburseDate().toLocalDateTime().toLocalDate())
                || loanDto.getRepaymentStartDate().isEqual(loanDto.getDisburseDate().toLocalDateTime().toLocalDate()))) {
            throw new BadRequestException("Disbursement date cannot be greater than or equal to loan repayment start date");
        }


        List<CustomRepaymentDateRange> ranges = loanDto.getRepaymentDateRange();
        if (ranges == null || ranges.isEmpty()) {
            return errors;
        }
        List<CustomRepaymentDateRange> sortedRanges = new ArrayList<>(loanDto.getRepaymentDateRange());
        sortedRanges.sort(Comparator.comparing(CustomRepaymentDateRange::getRepaymentDate));

        CustomRepaymentDateRange lastRange = sortedRanges.get(sortedRanges.size() - 1);
        if( lastRange.getRepaymentDate().isAfter(endDate)) {
            throw new BadRequestException("Last repayment date cannot be greater than loan tenor");
        }


//        errors.addAll(validateRanges(ranges, businessDate, loanDto.getTenorValue(), loanDto.getTenorPeriod().name()));

        return errors;
    }

    /**
     * Validates that the repayment periods span the entire loan tenor
     */
    private static List<String> validateTenorCoverage(List<CustomRepaymentDateRange> ranges, LocalDate loanStartDate, Integer tenorValue, String tenorUnit) {
        List<String> errors = new ArrayList<>();

        // Calculate total loan tenor in days
        long expectedTotalDays = calculateTenorInDays(tenorValue, tenorUnit, loanStartDate);

        // Calculate actual total days from repayment periods
        long actualTotalDays = ranges.stream()
                .mapToLong(range -> range.getDaysInTenor())
                .sum();

        if (actualTotalDays != expectedTotalDays) {
            errors.add(String.format("Total repayment period days (%d) does not match loan tenor (%d %s = %d days). " +
                            "The repayment schedule must span the entire loan tenor.",
                    actualTotalDays, tenorValue, tenorUnit.toLowerCase(), expectedTotalDays));
        }

        // Additional validation: Check if the last repayment date matches expected loan end date
        LocalDate expectedLoanEndDate = calculateLoanEndDate(loanStartDate, tenorValue, tenorUnit);

        // Sort ranges to get the last repayment date
        List<CustomRepaymentDateRange> sortedRanges = new ArrayList<>(ranges);
        sortedRanges.sort(Comparator.comparing(CustomRepaymentDateRange::getRepaymentDate));

        if (!sortedRanges.isEmpty()) {
            LocalDate lastRepaymentDate = sortedRanges.get(sortedRanges.size() - 1).getRepaymentDate();

            if (!lastRepaymentDate.equals(expectedLoanEndDate)) {
                errors.add(String.format("Last repayment date (%s) does not match expected loan end date (%s) " +
                                "based on tenor %d %s from loan start date %s.",
                        lastRepaymentDate, expectedLoanEndDate, tenorValue, tenorUnit.toLowerCase(), loanStartDate));
            }
        }

        return errors;
    }

    /**
     * Calculates the loan tenor in days
     */
    private static long calculateTenorInDays(Integer tenorValue, String tenorUnit, LocalDate loanStartDate) {
        if (tenorValue == null || tenorValue <= 0) {
            throw new IllegalArgumentException("Tenor value must be positive");
        }

        if (tenorUnit == null || tenorUnit.trim().isEmpty()) {
            throw new IllegalArgumentException("Tenor unit cannot be null or empty");
        }

        String unit = tenorUnit.trim().toUpperCase();

        switch (unit) {
            case "HOURS":
                return tenorValue / 24;
            case "DAYS":
                return tenorValue;
            case "WEEKS":
                return tenorValue * 7;
            case "MONTHS":
                LocalDate endDate = loanStartDate.plusMonths(tenorValue);
                return java.time.temporal.ChronoUnit.DAYS.between(loanStartDate, endDate);
            case "YEARS":
                LocalDate endDateYears = loanStartDate.plusYears(tenorValue);
                return java.time.temporal.ChronoUnit.DAYS.between(loanStartDate, endDateYears);
            default:
                throw new IllegalArgumentException("Invalid tenor unit: " + tenorUnit +
                        ". Supported units are: HOURS, DAYS, WEEKS, MONTHS, YEARS");
        }
    }

    /**
     * Calculates the expected loan end date based on tenor
     */
    private static LocalDate calculateLoanEndDate(LocalDate loanStartDate, Integer tenorValue, String tenorUnit) {
        if (tenorValue == null || tenorValue <= 0) {
            throw new IllegalArgumentException("Tenor value must be positive");
        }

        String unit = tenorUnit.trim().toUpperCase();

        switch (unit) {
            case "HOURS":
                return loanStartDate.plusDays(tenorValue / 24);
            case "DAYS":
                return loanStartDate.plusDays(tenorValue);
            case "WEEKS":
                return loanStartDate.plusWeeks(tenorValue);
            case "MONTHS":
                return loanStartDate.plusMonths(tenorValue);
            case "YEARS":
                return loanStartDate.plusYears(tenorValue);
            default:
                throw new IllegalArgumentException("Invalid tenor unit: " + tenorUnit +
                        ". Supported units are: HOURS, DAYS, WEEKS, MONTHS, YEARS");
        }
    }

    /**
     * Validates and normalizes the payload.
     * Sorts ranges only if validation passes.
     */
    public static List<String> validateAndNormalize(LoanDto loanDto, Boolean isSlab, LocalDate businessDate) {
        List<String> errors = validate(loanDto, isSlab, businessDate, null);

        if (errors.isEmpty()) {
            normalize(loanDto);
        }

        return errors;
    }

    /**
     * Validates and normalizes the payload with tenor validation.
     * Sorts ranges only if validation passes.
     */
    public static List<String> validateAndNormalize(LoanDto loanDto, Boolean isSlab, LocalDate businessDate, Integer tenorValue, String tenorUnit) {
        List<String> errors = validate(loanDto, isSlab, businessDate, null);

        if (errors.isEmpty()) {
            normalize(loanDto);
        }

        return errors;
    }

    /**
     * Convenience method for validateAndNormalize using current date.
     */
    public static List<String> validateAndNormalize(LoanDto loanDto, Boolean isSlab) {
        return validateAndNormalize(loanDto, isSlab, LocalDate.now(), null, null);
    }

    /**
     * Convenience method for validateAndNormalize with tenor validation using current date.
     */
    public static List<String> validateAndNormalize(LoanDto loanDto, Boolean isSlab, Integer tenorValue, String tenorUnit) {
        return validateAndNormalize(loanDto, isSlab, LocalDate.now(), tenorValue, tenorUnit);
    }

    /**
     * Normalizes payload by sorting customDateRanges by repaymentDate (due date).
     * Only call this after successful validation to avoid NPEs.
     */
    public static void normalize(LoanDto loanDto) {
        if (loanDto == null || loanDto.getRepaymentDateRange() == null) {
            return;
        }
        loanDto.getRepaymentDateRange().removeIf(range -> range == null);
        loanDto.getRepaymentDateRange().sort(Comparator.comparing(CustomRepaymentDateRange::getRepaymentDate));
    }

    private static List<String> validateRanges(List<CustomRepaymentDateRange> ranges, LocalDate loanStartDate, Integer tenorValue, String tenorUnit) {
        List<String> errors = new ArrayList<>();
        List<CustomRepaymentDateRange> validRanges = new ArrayList<>();

        for (int i = 0; i < ranges.size(); i++) {
            CustomRepaymentDateRange range = ranges.get(i);

            if (range == null) {
                errors.add("customDateRanges[" + i + "] must not be null.");
                continue;
            }

            LocalDate dueDate = range.getRepaymentDate();
            Integer daysInTenor = range.getDaysInTenor();
            boolean isValid = true;

            if (dueDate == null) {
                errors.add("customDateRanges[" + i + "].repaymentDate is required.");
                isValid = false;
            } else if (dueDate.isBefore(loanStartDate.plusDays(1))) {
                errors.add("customDateRanges[" + i + "].repaymentDate (" + dueDate +
                        ") must be after loan start date (" + loanStartDate + ").");
                isValid = false;
            }

            if (daysInTenor == null) {
                errors.add("customDateRanges[" + i + "].daysInTenor is required.");
                isValid = false;
            } else if (daysInTenor <= 0) {
                errors.add("customDateRanges[" + i + "].daysInTenor must be a positive integer.");
                isValid = false;
            }

            if (isValid) {
                validRanges.add(range);
            }
        }

        // Only check continuity if we have valid ranges
        if (!validRanges.isEmpty()) {
            errors.addAll(validateContinuity(validRanges, loanStartDate));

            // Validate that repayment periods span the entire loan tenor
            if (tenorValue != null && tenorUnit != null) {
                errors.addAll(validateTenorCoverage(validRanges, loanStartDate, tenorValue, tenorUnit));
            }
        }

        return errors;
    }

    private static List<String> validateContinuity(List<CustomRepaymentDateRange> ranges, LocalDate loanStartDate) {
        List<String> errors = new ArrayList<>();

        // Sort a copy for continuity checking without modifying original
        List<CustomRepaymentDateRange> sortedRanges = new ArrayList<>(ranges);
        sortedRanges.sort(Comparator.comparing(CustomRepaymentDateRange::getRepaymentDate));

        // Check for duplicate due dates
        for (int i = 1; i < sortedRanges.size(); i++) {
            if (sortedRanges.get(i).getRepaymentDate().equals(sortedRanges.get(i-1).getRepaymentDate())) {
                errors.add("Duplicate repayment date detected: " + sortedRanges.get(i).getRepaymentDate());
            }
        }

        // Check continuity: ensure periods are consecutive and cover the loan term properly
        LocalDate periodStart = loanStartDate;

        for (int i = 0; i < sortedRanges.size(); i++) {
            CustomRepaymentDateRange currentRange = sortedRanges.get(i);
            LocalDate currentDueDate = currentRange.getRepaymentDate();
            Integer daysInTenor = currentRange.getDaysInTenor();

            // Calculate expected due date based on period start and days in tenor
            LocalDate expectedDueDate = periodStart.plusDays(daysInTenor);

            if (!currentDueDate.equals(expectedDueDate)) {
                errors.add("Period " + (i + 1) + ": Due date " + currentDueDate +
                        " does not match expected due date " + expectedDueDate +
                        " (period start: " + periodStart + ", days in tenor: " + daysInTenor + ").");
            }

            // Validate that the tenor days match the actual period length
            long actualDays = java.time.temporal.ChronoUnit.DAYS.between(periodStart, currentDueDate);
            if (actualDays != daysInTenor) {
                errors.add("Period " + (i + 1) + ": daysInTenor (" + daysInTenor +
                        ") does not match actual days between period start " + periodStart +
                        " and due date " + currentDueDate + " (" + actualDays + " days).");
            }

            // Set next period start to current due date
            periodStart = currentDueDate;
        }

        return errors;
    }
}