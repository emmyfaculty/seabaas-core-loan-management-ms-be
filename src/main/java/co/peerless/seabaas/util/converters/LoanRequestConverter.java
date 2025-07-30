package co.peerless.seabaas.util.converters;

import co.peerless.seabaas.enums.LoanRequestType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class LoanRequestConverter implements AttributeConverter<LoanRequestType, String> {

    @Override
    public String convertToDatabaseColumn(LoanRequestType loanRequestType) {
        if (loanRequestType == null) {
            return null;
        }
        return loanRequestType.name(); // Store the enum constant's name in the database
    }

    @Override
    public LoanRequestType convertToEntityAttribute(String dbData) {
        try {
            // Try to match the string value from the database with the enum
            return LoanRequestType.valueOf(dbData);
        } catch (Exception e) {
            // If invalid value, default to a safe fallback value
            return LoanRequestType.BOOKING;
        }
    }
}
