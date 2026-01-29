package co.peerless.seabaas.duplicate.prevention;

import co.peerless.seabaas.exceptions.DuplicateRequestException;
import co.peerless.seabaas.util.Constants;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import org.aspectj.lang.reflect.MethodSignature;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.UUID;

@Slf4j
@Aspect
@Component
public class DuplicatePreventionAspect {

    private final CacheManager redisCacheManager;
    private final ObjectMapper objectMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private Cache duplicatePreventionCache;

    @Value("${duplicate-prevention.loan-creation-wait-time-in-minutes}")
    private int defaultWaitTimeInMinutes;

    public DuplicatePreventionAspect(CacheManager lmRedisCacheManager, ObjectMapper objectMapper, 
                                     RedisTemplate<String, Object> redisTemplate) {
        this.redisCacheManager = lmRedisCacheManager;
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
    }

    @Around("@annotation(duplicatePrevention)")
    public Object preventDuplicateTransactionApproval(ProceedingJoinPoint joinPoint, DuplicatePrevention duplicatePrevention) throws Throwable {

        if (duplicatePrevention.useTimeBasedPrevention()) {
            return preventTimeBasedDuplicate(joinPoint, duplicatePrevention);
        } else {
            return preventRequestIdBasedDuplicate(joinPoint, duplicatePrevention);
        }
    }

    private Object preventTimeBasedDuplicate(ProceedingJoinPoint joinPoint, DuplicatePrevention duplicatePrevention) throws Throwable {
        if (redisTemplate == null) {
            log.warn("Redis template not available, skipping duplicate prevention");
            return joinPoint.proceed();
        }

        // Check conditional parameter if specified
        String conditionalParam = duplicatePrevention.conditionalParam();
        String conditionalValue = duplicatePrevention.conditionalValue();
        if (!conditionalParam.isEmpty() && !conditionalValue.isEmpty()) {
            if (!shouldApplyDuplicatePrevention(joinPoint, conditionalParam, conditionalValue)) {
                log.debug("Conditional parameter {} does not match value {}, skipping duplicate prevention", conditionalParam, conditionalValue);
                return joinPoint.proceed();
            }
        }

        try {
            // Get request body from method arguments
            Object[] args = joinPoint.getArgs();
            Object requestObj = null;
            
            // Find the first non-primitive, non-String argument (usually the request body)
            for (Object arg : args) {
                if (arg != null && !isPrimitiveOrWrapper(arg.getClass()) && !(arg instanceof String)) {
                    requestObj = arg;
                    break;
                }
            }

            if (requestObj == null) {
                log.warn("No request object found in method arguments, skipping duplicate prevention");
                return joinPoint.proceed();
            }

            // Generate hash from request body
            String jsonString = objectMapper.writeValueAsString(requestObj);
            
            // Include additional parameters in the hash if specified
            String[] includeParams = duplicatePrevention.includeParams();
            if (includeParams.length > 0) {
                StringBuilder signatureBuilder = new StringBuilder(jsonString);
                MethodSignature methodSignature = (MethodSignature) joinPoint.getSignature();
                String[] parameterNames = methodSignature.getParameterNames();
                
                for (String paramName : includeParams) {
                    for (int i = 0; i < parameterNames.length; i++) {
                        if (parameterNames[i].equals(paramName) && args[i] != null) {
                            signatureBuilder.append(":").append(paramName).append("=").append(args[i]);
                            break;
                        }
                    }
                }
                jsonString = signatureBuilder.toString();
            }
            
            String requestSignature = String.valueOf(jsonString.hashCode());
            
            // Determine wait time
            int waitTimeInMinutes = duplicatePrevention.waitTimeInMinutes() > 0 
                ? duplicatePrevention.waitTimeInMinutes() 
                : defaultWaitTimeInMinutes;
            
            String cacheKey = "duplicate-prevention:" + joinPoint.getSignature().toShortString() + ":" + requestSignature;
            
            // Check if request exists in Redis
            Boolean exists = redisTemplate.hasKey(cacheKey);
            
            if (Boolean.TRUE.equals(exists)) {
                long remainingSeconds = redisTemplate.getExpire(cacheKey);
                long remainingMinutes = (remainingSeconds / 60) + 1;
                throw new DuplicateRequestException(
                    String.format("Duplicate request detected. Please wait %d minute(s) before resubmitting the same request.", remainingMinutes)
                );
            }
            
            // Store request signature in Redis with TTL
            redisTemplate.opsForValue().set(cacheKey, "1", Duration.ofMinutes(waitTimeInMinutes));
            
            log.info("Duplicate Prevention Aspect | Stored request signature in Redis with TTL of {} minutes", waitTimeInMinutes);
            
        } catch (DuplicateRequestException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Error applying time-based duplicate prevention, proceeding with request", e);
        }
        
        return joinPoint.proceed();
    }

    private Object preventRequestIdBasedDuplicate(ProceedingJoinPoint joinPoint, DuplicatePrevention duplicatePrevention) throws Throwable {
        if (redisCacheManager != null) {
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
                hashCode = jsonString.hashCode();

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
                } catch(Exception e) {
                    log.warn("Unable to access redis cache: {}", duplicatePrevention.cacheKey(), e);
                }
            }
        }
        return joinPoint.proceed();
    }

    private boolean isPrimitiveOrWrapper(Class<?> clazz) {
        return clazz.isPrimitive() || 
               clazz == Boolean.class || 
               clazz == Byte.class || 
               clazz == Character.class || 
               clazz == Short.class || 
               clazz == Integer.class || 
               clazz == Long.class || 
               clazz == Float.class || 
               clazz == Double.class;
    }
    
    private boolean shouldApplyDuplicatePrevention(ProceedingJoinPoint joinPoint, String conditionalParam, String conditionalValue) {
        try {
            Object[] args = joinPoint.getArgs();
            MethodSignature methodSignature = (MethodSignature) joinPoint.getSignature();
            String[] parameterNames = methodSignature.getParameterNames();

            // First check method parameters
            for (int i = 0; i < parameterNames.length; i++) {
                if (parameterNames[i].equals(conditionalParam)) {
                    Object paramValue = args[i];
                    if (paramValue != null) {
                        // Handle enum values by comparing their name
                        String valueStr = paramValue instanceof Enum ? ((Enum<?>) paramValue).name() : paramValue.toString();
                        return conditionalValue.equals(valueStr);
                    }
                    // Method parameter is null, continue to check request body
                    break;
                }
            }

            // If not found in method parameters or parameter is null, check inside request body
            for (Object arg : args) {
                if (arg != null && !isPrimitiveOrWrapper(arg.getClass()) && !(arg instanceof String)) {
                    Object fieldValue = getFieldValue(arg, conditionalParam);
                    if (fieldValue != null) {
                        String valueStr = fieldValue instanceof Enum ? ((Enum<?>) fieldValue).name() : fieldValue.toString();
                        return conditionalValue.equals(valueStr);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Error checking conditional parameter for duplicate prevention", e);
        }
        return false;
    }

    private Object getFieldValue(Object obj, String fieldPath) {
        try {
            // Handle nested field paths like "loan.loanBookingChannel"
            String[] parts = fieldPath.split("\\.");
            Object current = obj;

            for (String part : parts) {
                if (current == null) {
                    return null;
                }

                Class<?> clazz = current.getClass();
                Field field = null;

                // Try to find the field in the class hierarchy
                while (clazz != null && field == null) {
                    try {
                        field = clazz.getDeclaredField(part);
                    } catch (NoSuchFieldException e) {
                        clazz = clazz.getSuperclass();
                    }
                }

                if (field != null) {
                    field.setAccessible(true);
                    current = field.get(current);
                } else {
                    return null;
                }
            }

            return current;
        } catch (Exception e) {
            log.debug("Could not get field value for path: {}", fieldPath, e);
            return null;
        }
    }
}
