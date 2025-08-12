package co.peerless.seabaas.util;

import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.dto.request.CustomDateRange;
import co.peerless.seabaas.model.lms.LoanModel;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;



public final class CustomDateRangeValidationUtil {

    private CustomDateRangeValidationUtil() {}

    /**
     * Validates customDateRanges in the loan payload.
     *
     * @param loanDto the loan data transfer object
     * @param isSlab whether slab pricing is enabled
     * @param businessDate the reference date for validation
     * @return list of validation errors (empty if valid)
     */
    public static List<String> validate(LoanDto loanDto, Boolean isSlab, LocalDate businessDate) {
        List<String> errors = new ArrayList<>();

        if (Boolean.TRUE.equals(isSlab)) {
            if (loanDto == null) {
                errors.add("LoanDto payload is required when isSlab is true.");
                return errors;
            }

            if (loanDto.getCustomDateRange() == null || loanDto.getCustomDateRange().isEmpty()) {
                errors.add("customDateRanges is required when isSlab is true.");
            }
        }

        // If isSlab is false/null and payload is null, no validation needed
        if (loanDto == null) {
            return errors;
        }

        List<CustomDateRange> ranges = loanDto.getCustomDateRange();
        if (ranges == null || ranges.isEmpty()) {
            return errors;
        }

        errors.addAll(validateRanges(ranges, businessDate));

        return errors;
    }

    /**
     * Convenience method using current date as business date.
     */
    public static List<String> validate(LoanDto loanDto, Boolean isSlab) {
        return validate(loanDto, isSlab, LocalDate.now());
    }

    /**
     * Validates and normalizes the payload.
     * Sorts ranges only if validation passes.
     */
    public static List<String> validateAndNormalize(LoanDto loanDto, Boolean isSlab, LocalDate businessDate) {
        List<String> errors = validate(loanDto, isSlab, businessDate);

        if (errors.isEmpty()) {
            normalize(loanDto);
        }

        return errors;
    }

    /**
     * Convenience method for validateAndNormalize using current date.
     */
    public static List<String> validateAndNormalize(LoanDto loanDto, Boolean isSlab) {
        return validateAndNormalize(loanDto, isSlab, LocalDate.now());
    }

    /**
     * Normalizes payload by sorting customDateRanges by startDate.
     * Only call this after successful validation to avoid NPEs.
     */
    public static void normalize(LoanDto loanDto) {
        if (loanDto == null || loanDto.getCustomDateRange() == null) {
            return;
        }
        loanDto.getCustomDateRange().removeIf(range -> range == null);
        loanDto.getCustomDateRange().sort(Comparator.comparing(CustomDateRange::getStartDate));
    }

    private static List<String> validateRanges(List<CustomDateRange> ranges, LocalDate referenceDate) {
        List<String> errors = new ArrayList<>();
        List<CustomDateRange> validRanges = new ArrayList<>();
        for (int i = 0; i < ranges.size(); i++) {
            CustomDateRange range = ranges.get(i);

            if (range == null) {
                errors.add("customDateRanges[" + i + "] must not be null.");
                continue;
            }
            LocalDate start = range.getStartDate();
            Integer days = range.getDaysInTenor();
            boolean isValid = true;

            if (start == null) {
                errors.add("customDateRanges[" + i + "].startDate is required.");
                isValid = false;
            } else if (start.isBefore(referenceDate)) {
                errors.add("customDateRanges[" + i + "].startDate (" + start +
                        ") must be " + referenceDate + " or a future date.");
                isValid = false;
            }

            if (days == null) {
                errors.add("customDateRanges[" + i + "].daysInTenor is required.");
                isValid = false;
            } else if (days <= 0) {
                errors.add("customDateRanges[" + i + "].daysInTenor must be a positive integer.");
                isValid = false;
            }

            if (isValid) {
                validRanges.add(range);
            }
        }

        // Only check continuity if we have valid ranges
        if (!validRanges.isEmpty()) {
            errors.addAll(validateContinuity(validRanges));
        }

        return errors;
    }

    private static List<String> validateContinuity(List<CustomDateRange> ranges) {
        List<String> errors = new ArrayList<>();

        // Sort a copy for continuity checking without modifying original
        List<CustomDateRange> sortedRanges = new ArrayList<>(ranges);
        sortedRanges.sort(Comparator.comparing(CustomDateRange::getStartDate));

        // Check for duplicate start dates
        for (int i = 1; i < sortedRanges.size(); i++) {
            if (sortedRanges.get(i).getStartDate().equals(sortedRanges.get(i-1).getStartDate())) {
                errors.add("Duplicate start date detected: " + sortedRanges.get(i).getStartDate());
            }
        }

        // Check continuity: no overlaps, no gaps
        for (int i = 1; i < sortedRanges.size(); i++) {
            CustomDateRange prev = sortedRanges.get(i - 1);
            CustomDateRange curr = sortedRanges.get(i);

            LocalDate expectedNextStart = prev.getStartDate().plusDays(prev.getDaysInTenor());

            if (curr.getStartDate().isBefore(expectedNextStart)) {
                errors.add("Overlap detected: range starting " + curr.getStartDate() +
                        " begins before previous period ends (" + expectedNextStart + ").");
            } else if (curr.getStartDate().isAfter(expectedNextStart)) {
                errors.add("Gap detected: range starting " + curr.getStartDate() +
                        " should start on " + expectedNextStart + " to be continuous.");
            }
        }

        return errors;
    }
}