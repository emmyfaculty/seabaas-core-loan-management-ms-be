package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.EODStatusEnum;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.apache.commons.lang.StringUtils;


@Converter(autoApply = true)
public class EODStatusConverter implements AttributeConverter<EODStatusEnum, String> {

    @Override
    public String convertToDatabaseColumn(EODStatusEnum eodStatusEnum) {
        if (eodStatusEnum == null) {
            return null;
        }
        return eodStatusEnum.name(); // Store the enum constant's name in the database
    }

    @Override
    public EODStatusEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return EODStatusEnum.valueOf(StringUtils.capitalize(dbData));
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return EODStatusEnum.Failed;
        }
    }
}
