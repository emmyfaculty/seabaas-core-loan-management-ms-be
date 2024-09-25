package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.DisbursementAccountSourceEnum;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class DisbursementAccountSourceConverter implements AttributeConverter<DisbursementAccountSourceEnum, String> {

    @Override
    public String convertToDatabaseColumn(DisbursementAccountSourceEnum disbursementAccountSourceEnum) {
        if (disbursementAccountSourceEnum == null) {
            return null;
        }
        return disbursementAccountSourceEnum.name(); // Store the enum constant's name in the database
    }

    @Override
    public DisbursementAccountSourceEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return DisbursementAccountSourceEnum.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return DisbursementAccountSourceEnum.CUSTOMER_REPAYMENT_ACCOUNT;
        }
    }
}
