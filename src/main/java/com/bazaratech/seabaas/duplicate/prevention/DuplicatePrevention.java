package com.bazaratech.seabaas.duplicate.prevention;

import com.bazaratech.seabaas.util.Constants;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface DuplicatePrevention {

    String cacheKey() default "requestId"; // Names of request parameters to use for cache key

}
