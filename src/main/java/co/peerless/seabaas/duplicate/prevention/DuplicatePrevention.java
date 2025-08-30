package co.peerless.seabaas.duplicate.prevention;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface DuplicatePrevention {

    String cacheKey() default "requestId"; // Names of request parameters to use for cache key

}
