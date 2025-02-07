package com.bazaratech.seabaas.util.converters;

import com.bazaratech.seabaas.enums.LoanTenurePeriod;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class LoanTenurePeriodConverter implements AttributeConverter<LoanTenurePeriod, Integer> {

    @Override
    public Integer convertToDatabaseColumn(LoanTenurePeriod attribute) {
        return (attribute == null) ? null : attribute.getValue();
    }

    @Override
    public LoanTenurePeriod convertToEntityAttribute(Integer dbData) {
        if (dbData == null) {
            return null;
        }
        for (LoanTenurePeriod period : LoanTenurePeriod.values()) {
            if (period.getValue() == dbData) {
                return period;
            }
        }
        throw new IllegalArgumentException("Unknown LoanTenurePeriod value: " + dbData);
    }
}
