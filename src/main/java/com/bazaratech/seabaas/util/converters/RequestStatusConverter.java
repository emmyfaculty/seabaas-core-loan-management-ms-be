package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class RequestStatusConverter implements AttributeConverter<RequestStatusEnum, String> {

    @Override
    public String convertToDatabaseColumn(RequestStatusEnum requestStatusEnum) {
        if (requestStatusEnum == null) {
            return null;
        }
        return requestStatusEnum.name(); // Store the enum constant's name in the database
    }

    @Override
    public RequestStatusEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return RequestStatusEnum.valueOf(dbData);
        } catch (IllegalArgumentException | NullPointerException e) {
            // If invalid value, default to a safe fallback value
            return RequestStatusEnum.INACTIVE;
        }
    }
}
