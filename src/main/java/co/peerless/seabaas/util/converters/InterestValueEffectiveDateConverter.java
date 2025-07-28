package co.peerless.seabaas.util.converters;

import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class InterestValueEffectiveDateConverter implements AttributeConverter<InterestValueEffectiveDateEnum, String> {

    @Override
    public String convertToDatabaseColumn(InterestValueEffectiveDateEnum bulletType) {
        if (bulletType == null) {
            return null;
        }
        return bulletType.name(); // Store the enum constant's name in the database
    }

    @Override
    public InterestValueEffectiveDateEnum convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return InterestValueEffectiveDateEnum.valueOf(dbData);
        } catch (Exception e) {
            // If invalid value, default to a safe fallback value
            return InterestValueEffectiveDateEnum.ON_APPROVAL;
        }
    }
}
