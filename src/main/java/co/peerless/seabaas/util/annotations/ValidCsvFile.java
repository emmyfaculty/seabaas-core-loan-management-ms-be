package co.peerless.seabaas.util.annotations;

import co.peerless.seabaas.util.annotations.impl.CsvFileValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = CsvFileValidator.class)
@Target({ ElementType.PARAMETER, ElementType.FIELD })
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidCsvFile {

    String message() default "Invalid CSV file";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
