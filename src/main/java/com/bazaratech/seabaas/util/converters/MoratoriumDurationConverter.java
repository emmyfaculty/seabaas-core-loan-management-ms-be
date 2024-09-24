package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class MoratoriumDurationConverter implements AttributeConverter<MoratoriumDuration, String> {

    @Override
    public String convertToDatabaseColumn(MoratoriumDuration moratoriumDuration) {
        if (moratoriumDuration == null) {
            return null;
        }
        return moratoriumDuration.name(); // Store the enum constant's name in the database
    }

    @Override
    public MoratoriumDuration convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return MoratoriumDuration.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return MoratoriumDuration.INCLUDED_IN_LOAN;
        }
    }
}
