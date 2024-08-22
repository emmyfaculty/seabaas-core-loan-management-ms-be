package com.bazaratech.seabaas.duplicate.prevention;

import com.bazaratech.seabaas.exceptions.DuplicateRequestException;
import com.bazaratech.seabaas.util.Constants;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.UUID;

@Slf4j
@Aspect
@Component
public class DuplicatePreventionAspect {

    private final CacheManager redisCacheManager;

    private final ObjectMapper objectMapper;

    private Cache duplicatePreventionCache;


    public DuplicatePreventionAspect(CacheManager lmRedisCacheManager, ObjectMapper objectMapper) {
        this.redisCacheManager = lmRedisCacheManager;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(duplicatePrevention)")
    public Object preventDuplicateTransactionApproval(ProceedingJoinPoint joinPoint, DuplicatePrevention duplicatePrevention) throws Throwable {

        if (redisCacheManager != null) {

            Object obj = null;
            UUID requestId = null;

            Integer hashCode = null;

            try {

                if (duplicatePreventionCache == null) {

                    duplicatePreventionCache = redisCacheManager.getCache(StringUtils.join(new String[]{Constants.MODULE_NAME, Constants.LM_DUPLICATE_PREVENTION_CACHE_NAME}, "-"));
                }

                //Get the class for the first argument from the join point usually the request object
                Object requestObj = joinPoint.getArgs()[0];

                Class<?> clazz = requestObj.getClass();

                Field requestIdField = null;

                String jsonString = null;

                requestIdField = clazz.getDeclaredField(duplicatePrevention.cacheKey());

                // Make the field accessible (if it's private)
                requestIdField.setAccessible(true);

                // Get the value of the field from the object
                requestId = (UUID) requestIdField.get(requestObj);

                jsonString = objectMapper.writeValueAsString(requestObj);

                // Make the field accessible (if it's private)
                requestIdField.setAccessible(true);

                // Get the value of the field from the object
                requestId = (UUID) requestIdField.get(requestObj);

                log.info("Duplicate Prevention Aspect | preventDuplicateTransactionApproval | checking for request hash uniqueness on request id: {}", requestId);

                Integer checkForDuplicateRequestHash = (Integer) (duplicatePreventionCache.get(requestId) != null ? duplicatePreventionCache.get(requestId).get() : null);

                //Check to see if request is duplicated;
                if (hashCode.equals(checkForDuplicateRequestHash)) {
                    throw new DuplicateRequestException("Duplicate request detected, kindly confirm status of previous request or wait 5 minutes to resubmit: " + requestId);
                }
            } catch(DataAccessResourceFailureException e) {

                log.warn("Unable to access redis cache: {}", duplicatePrevention.cacheKey(), e);

            } catch (DuplicateRequestException e) {
                log.warn("Error validating request hash uniqueness: {}", duplicatePrevention.cacheKey(), e);

                throw new RuntimeException(e);

            } catch (Exception e) {
                log.warn("Error applying duplicate prevention cache:", e);

            }

            if (requestId != null) {
                log.info("Duplicate Prevention Aspect | preventDuplicateTransactionApproval | storing request hash in cache: {} for request Id", requestId);

                try {
                    duplicatePreventionCache.putIfAbsent(requestId, hashCode);


                } catch(DataAccessResourceFailureException e) {

                    log.warn("Unable to access redis cache: {}", duplicatePrevention.cacheKey(), e);

                }
            }
        }
        return joinPoint.proceed();


    }
}
