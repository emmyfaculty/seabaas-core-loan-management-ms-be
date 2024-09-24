package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.OverdraftRolloverSpecificationEnum;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class OverdraftRolloverSpecificationConverter implements AttributeConverter<OverdraftRolloverSpecificationEnum, String> {

    @Override
    public String convertToDatabaseColumn(OverdraftRolloverSpecificationEnum overdraftRolloverSpecificationEnum) {
        if (overdraftRolloverSpecificationEnum == null) {
            return null;
        }
        return overdraftRolloverSpecificationEnum.name(); // Store the enum constant's name in the database
    }

    @Override
    public OverdraftRolloverSpecificationEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return OverdraftRolloverSpecificationEnum.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return OverdraftRolloverSpecificationEnum.MANUAL;
        }
    }
}
