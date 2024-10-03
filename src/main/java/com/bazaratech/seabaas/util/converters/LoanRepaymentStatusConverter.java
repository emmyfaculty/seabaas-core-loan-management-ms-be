package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class LoanRepaymentStatusConverter implements AttributeConverter<LoanRepaymentStatus, String> {

    @Override
    public String convertToDatabaseColumn(LoanRepaymentStatus loanRepaymentStatus) {
        if (loanRepaymentStatus == null) {
            return null;
        }
        return loanRepaymentStatus.name(); // Store the enum constant's name in the database
    }

    @Override
    public LoanRepaymentStatus convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return LoanRepaymentStatus.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return LoanRepaymentStatus.NOT_DUE;
        }
    }
}
