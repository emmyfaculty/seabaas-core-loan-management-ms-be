package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.TranchMethodEnum;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class TranchMethodConverter implements AttributeConverter<TranchMethodEnum, String> {

    @Override
    public String convertToDatabaseColumn(TranchMethodEnum tranchMethodEnum) {
        if (tranchMethodEnum == null) {
            return null;
        }
        return tranchMethodEnum.name(); // Store the enum constant's name in the database
    }

    @Override
    public TranchMethodEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return TranchMethodEnum.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return TranchMethodEnum.AdhocTranche;
        }
    }
}
