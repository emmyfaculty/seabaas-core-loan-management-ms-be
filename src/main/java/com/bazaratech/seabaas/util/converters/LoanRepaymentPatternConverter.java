package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class LoanRepaymentPatternConverter implements AttributeConverter<LoanRepaymentPattern, String> {

    @Override
    public String convertToDatabaseColumn(LoanRepaymentPattern loanRepaymentPattern) {
        if (loanRepaymentPattern == null) {
            return null;
        }
        return loanRepaymentPattern.name(); // Store the enum constant's name in the database
    }

    @Override
    public LoanRepaymentPattern convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return LoanRepaymentPattern.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return LoanRepaymentPattern.FIXED;
        }
    }
}
