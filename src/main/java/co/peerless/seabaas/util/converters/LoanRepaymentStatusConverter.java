package co.peerless.seabaas.util.converters;

import co.peerless.seabaas.enums.LoanRepaymentStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import jakarta.validation.constraints.Null;

import java.util.Locale;

@Converter(autoApply = true)
public class LoanRepaymentStatusConverter implements AttributeConverter<LoanRepaymentStatus, String> {

    @Override
    public String convertToDatabaseColumn(LoanRepaymentStatus loanRepaymentStatus) {
        if (loanRepaymentStatus == null) {
            return null;
        }
        return loanRepaymentStatus.name(); // Store the enum constant's name in the database
    }

    @Override
    public LoanRepaymentStatus convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }

        String normalized = dbData.trim();
        if (normalized.isEmpty() || "null".equalsIgnoreCase(normalized)) {
            return null;
        }

        try {
            return LoanRepaymentStatus.valueOf(normalized.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return null;
        }
    }
}
