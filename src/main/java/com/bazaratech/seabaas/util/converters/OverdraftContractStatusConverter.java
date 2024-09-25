package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.LoanCustomTenorPeriod;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class OverdraftContractStatusConverter implements AttributeConverter<OverdraftContractStatus, String> {

    @Override
    public String convertToDatabaseColumn(OverdraftContractStatus overdraftContractStatus) {
        if (overdraftContractStatus == null) {
            return null;
        }
        return overdraftContractStatus.name(); // Store the enum constant's name in the database
    }

    @Override
    public OverdraftContractStatus convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return OverdraftContractStatus.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return OverdraftContractStatus.INACTIVE;
        }
    }
}
