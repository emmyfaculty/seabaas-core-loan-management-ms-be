package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.MoratoriumTypeEnum;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class MoratoriumTypeConverter implements AttributeConverter<MoratoriumTypeEnum, String> {

    @Override
    public String convertToDatabaseColumn(MoratoriumTypeEnum moratoriumType) {
        if (moratoriumType == null) {
            return null;
        }
        return moratoriumType.name(); // Store the enum constant's name in the database
    }

    @Override
    public MoratoriumTypeEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return MoratoriumTypeEnum.valueOf(dbData);
        } catch (Exception e) {
            // If invalid value, default to a safe fallback value
            return MoratoriumTypeEnum.Principal_and_interest;
        }
    }
}
