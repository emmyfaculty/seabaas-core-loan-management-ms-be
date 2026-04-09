package co.peerless.seabaas.util.annotations.impl;


import co.peerless.seabaas.util.annotations.TwoDecimalPlaces;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.math.BigDecimal;

/**
 * Author: Nathan
 */

public class TwoDecimalPlacesValidator implements ConstraintValidator<TwoDecimalPlaces, BigDecimal> {
    @Override
    public boolean isValid(BigDecimal value, ConstraintValidatorContext context) {
        if (value == null) return true; // Let @NotNull handle null validation

        // Check if the value has exactly 2 decimal places
        return value.scale() == 2 && value.remainder(BigDecimal.valueOf(0.01)).compareTo(BigDecimal.ZERO) == 0;
    }
}
