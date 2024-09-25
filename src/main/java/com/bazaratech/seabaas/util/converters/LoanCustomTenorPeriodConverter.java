package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.LoanCustomTenorPeriod;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class LoanCustomTenorPeriodConverter implements AttributeConverter<LoanCustomTenorPeriod, String> {

    @Override
    public String convertToDatabaseColumn(LoanCustomTenorPeriod loanCustomTenorPeriod) {
        if (loanCustomTenorPeriod == null) {
            return null;
        }
        return loanCustomTenorPeriod.name(); // Store the enum constant's name in the database
    }

    @Override
    public LoanCustomTenorPeriod convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return LoanCustomTenorPeriod.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return LoanCustomTenorPeriod.DAYS;
        }
    }
}
