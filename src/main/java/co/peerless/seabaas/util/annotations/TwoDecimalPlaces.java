package co.peerless.seabaas.util.annotations;

import co.peerless.seabaas.util.annotations.impl.TwoDecimalPlacesValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TwoDecimalPlacesValidator.class)
public @interface TwoDecimalPlaces {
    String message() default "Value must have exactly 2 decimal places";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
