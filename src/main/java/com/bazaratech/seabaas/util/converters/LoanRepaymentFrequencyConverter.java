package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class LoanRepaymentFrequencyConverter implements AttributeConverter<LoanRepaymentFrequency, String> {

    @Override
    public String convertToDatabaseColumn(LoanRepaymentFrequency loanRepaymentFrequency) {
        if (loanRepaymentFrequency == null) {
            return null;
        }
        return loanRepaymentFrequency.name(); // Store the enum constant's name in the database
    }

    @Override
    public LoanRepaymentFrequency convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return LoanRepaymentFrequency.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return LoanRepaymentFrequency.MONTHLY;
        }
    }
}
