package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class LoanTenorPeriodConverter implements AttributeConverter<LoanTenorPeriod, String> {

    @Override
    public String convertToDatabaseColumn(LoanTenorPeriod loanTenorPeriod) {
        if (loanTenorPeriod == null) {
            return null;
        }
        return loanTenorPeriod.name(); // Store the enum constant's name in the database
    }

    @Override
    public LoanTenorPeriod convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return LoanTenorPeriod.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return LoanTenorPeriod.DAYS;
        }
    }
}
