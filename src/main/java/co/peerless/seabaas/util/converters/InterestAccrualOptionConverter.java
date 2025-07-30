package co.peerless.seabaas.util.converters;

import co.peerless.seabaas.enums.InterestAccrualOptionEnum;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class InterestAccrualOptionConverter implements AttributeConverter<InterestAccrualOptionEnum, String> {

    @Override
    public String convertToDatabaseColumn(InterestAccrualOptionEnum bulletType) {
        if (bulletType == null) {
            return null;
        }
        return bulletType.name(); // Store the enum constant's name in the database
    }

    @Override
    public InterestAccrualOptionEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return InterestAccrualOptionEnum.valueOf(dbData);
        } catch (Exception e) {
            // If invalid value, default to a safe fallback value
            return InterestAccrualOptionEnum.ON_REQUEST_APPROVAL;
        }
    }
}
