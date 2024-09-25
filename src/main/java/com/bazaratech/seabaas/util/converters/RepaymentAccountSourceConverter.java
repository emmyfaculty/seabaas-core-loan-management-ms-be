package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.RepaymentAccountSourceEnum;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;


@Converter(autoApply = true)
public class RepaymentAccountSourceConverter implements AttributeConverter<RepaymentAccountSourceEnum, String> {

    @Override
    public String convertToDatabaseColumn(RepaymentAccountSourceEnum repaymentAccountSourceEnum) {
        if (repaymentAccountSourceEnum == null) {
            return null;
        }
        return repaymentAccountSourceEnum.name(); // Store the enum constant's name in the database
    }

    @Override
    public RepaymentAccountSourceEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return RepaymentAccountSourceEnum.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return RepaymentAccountSourceEnum.CUSTOMER_PRIMARY_ACCOUNT;
        }
    }
}
