package co.peerless.seabaas.duplicate.prevention;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface DuplicatePrevention {

    String cacheKey() default "requestId"; // Names of request parameters to use for cache key
    
    /**
     * Whether to use time-based duplicate prevention (based on request body hash)
     * If true, uses request body hash instead of requestId field
     */
    boolean useTimeBasedPrevention() default false;
    
    /**
     * Time window in minutes for duplicate prevention (only used when useTimeBasedPrevention is true)
     * Defaults to value from application.yml: duplicate-prevention.loan-creation-wait-time-in-minutes
     * Set to -1 to use default from configuration
     */
    int waitTimeInMinutes() default -1;
}
