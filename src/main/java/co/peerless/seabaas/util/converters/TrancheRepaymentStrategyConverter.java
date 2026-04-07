package co.peerless.seabaas.util.converters;

import co.peerless.seabaas.enums.TrancheRepaymentStrategy;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class TrancheRepaymentStrategyConverter implements AttributeConverter<TrancheRepaymentStrategy, String> {

    @Override
    public String convertToDatabaseColumn(TrancheRepaymentStrategy trancheRepaymentStrategy) {
        if (trancheRepaymentStrategy == null) {
            return null;
        }
        return trancheRepaymentStrategy.name();
    }

    @Override
    public TrancheRepaymentStrategy convertToEntityAttribute(String dbData) {
        try {
            return dbData == null ? null : TrancheRepaymentStrategy.valueOf(dbData);
        } catch (Exception e) {
            return null;
        }
    }
}
