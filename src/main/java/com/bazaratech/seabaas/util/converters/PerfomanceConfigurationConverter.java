package com.bazaratech.seabaas.util.converters;
import com.bazaratech.seabaas.enums.PerfomanceConfigurationEnum;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class PerfomanceConfigurationConverter implements AttributeConverter<PerfomanceConfigurationEnum, String> {

    @Override
    public String convertToDatabaseColumn(PerfomanceConfigurationEnum perfomanceConfiguration) {
        if (perfomanceConfiguration == null) {
            return null;
        }
        return perfomanceConfiguration.name(); // Store the enum constant's name in the database
    }

    @Override
    public PerfomanceConfigurationEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return PerfomanceConfigurationEnum.valueOf(dbData);
        } catch (Exception e) {
            // If invalid value, default to a safe fallback value
            return PerfomanceConfigurationEnum.Performing;
        }
    }
}
