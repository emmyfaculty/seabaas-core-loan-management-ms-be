package co.peerless.seabaas.util.converters;

import co.peerless.seabaas.enums.RepaymentStartDateBehavior;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class RepaymentStartDateBehaviorConverter implements AttributeConverter<RepaymentStartDateBehavior, String> {

    @Override
    public String convertToDatabaseColumn(RepaymentStartDateBehavior attribute) {
        if (attribute == null) return null;
        return attribute.name();
    }

    @Override
    public RepaymentStartDateBehavior convertToEntityAttribute(String dbData) {
        if (dbData == null) return null;
        try {
            return RepaymentStartDateBehavior.valueOf(dbData);
        } catch (Exception e) {
            return null;
        }
    }
}
