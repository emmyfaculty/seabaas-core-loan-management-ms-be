package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class DisbursementMethodConverter implements AttributeConverter<DisbursementMethodEnum, String> {

    @Override
    public String convertToDatabaseColumn(DisbursementMethodEnum disbursementMethodEnum) {
        if (disbursementMethodEnum == null) {
            return null;
        }
        return disbursementMethodEnum.name(); // Store the enum constant's name in the database
    }

    @Override
    public DisbursementMethodEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return DisbursementMethodEnum.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return DisbursementMethodEnum.NO_DISBURSEMENT;
        }
    }
}
