package co.peerless.seabaas.util;

import co.peerless.seabaas.client.user.UserProfileDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Holder class for managing tokens in a thread-safe manner using ThreadLocal.
 * This allows tokens to be accessible throughout the request/async processing lifecycle
 * without explicitly passing them through method parameters.
 * 
 * Usage:
 * <pre>
 * // Set token at the start of processing
 * TokenContextHolder.setSystemToken(token);
 * 
 * // Access token anywhere in the same thread
 * String token = TokenContextHolder.getSystemToken();
 * 
 * // Clean up when done (important!)
 * TokenContextHolder.clear();
 * </pre>
 */
@Slf4j
public class TokenContextHolder {
    
    private static final ThreadLocal<String> systemTokenContext = new ThreadLocal<>();
    private static final ThreadLocal<String> userTokenContext = new ThreadLocal<>();
    private static final ThreadLocal<UserProfileDto> systemProfileContext = new ThreadLocal<>();
    
    /**
     * Sets the system user token in the current thread context
     * 
     * @param token The system user access token
     */
    public static void setSystemToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            log.warn("Attempting to set null or empty system token in context");
            return;
        }
        systemTokenContext.set(token);
        log.debug("System token set in thread context");
    }
    
    /**
     * Gets the system user token from the current thread context
     * 
     * @return The system user access token, or null if not set
     */
    public static String getSystemToken() {
        String token = systemTokenContext.get();
        if (token == null) {
            log.warn("System token not found in thread context. Ensure token is set before use.");
        }
        return token;
    }
    
    /**
     * Sets the current user token in the thread context
     * 
     * @param token The user access token
     */
    public static void setUserToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            log.warn("Attempting to set null or empty user token in context");
            return;
        }
        userTokenContext.set(token);
        log.debug("User token set in thread context");
    }
    
    /**
     * Gets the current user token from the thread context
     * 
     * @return The user access token, or null if not set
     */
    public static String getUserToken() {
        return userTokenContext.get();
    }
    
    /**
     * Checks if system token is available in context
     * 
     * @return true if system token is set, false otherwise
     */
    public static boolean hasSystemToken() {
        return systemTokenContext.get() != null;
    }
    
    /**
     * Checks if user token is available in context
     * 
     * @return true if user token is set, false otherwise
     */
    public static boolean hasUserToken() {
        return userTokenContext.get() != null;
    }
    
    /**
     * Sets the system user profile in the current thread context
     */
    public static void setSystemProfile(UserProfileDto profile) {
        if (profile == null) {
            log.warn("Attempting to set null system profile in context");
            return;
        }
        systemProfileContext.set(profile);
        log.debug("System profile set in thread context");
    }

    /**
     * Gets the system user profile from the current thread context
     */
    public static UserProfileDto getSystemProfile() {
        return systemProfileContext.get();
    }

    /**
     * Clears all tokens from the current thread context.
     * IMPORTANT: Always call this in a finally block to prevent memory leaks!
     */
    public static void clear() {
        systemTokenContext.remove();
        userTokenContext.remove();
        systemProfileContext.remove();
        log.debug("Token context cleared for current thread");
    }
    
    /**
     * Clears only the system token from context
     */
    public static void clearSystemToken() {
        systemTokenContext.remove();
        log.debug("System token cleared from thread context");
    }
    
    /**
     * Clears only the user token from context
     */
    public static void clearUserToken() {
        userTokenContext.remove();
        log.debug("User token cleared from thread context");
    }
}
