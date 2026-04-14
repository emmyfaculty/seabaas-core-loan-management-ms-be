package co.peerless.seabaas.client.auth;

import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.request.UserLoginDto;
import co.peerless.seabaas.dto.response.UserAuthResponseDto;
import co.peerless.seabaas.exceptions.AuthenticationException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

@Service
@Slf4j
public class SystemUserAuthenticationService {

    private static final String SYSTEM_TOKEN_REDIS_KEY = "system:auth:token";
    private static final String SYSTEM_PROFILE_REDIS_KEY = "system:auth:profile";
    private static final long DEFAULT_TTL_SECONDS = 300;

    @Value("${credentials.system-account.username}")
    private String system_account_username;
    @Value("${credentials.system-account.password}")
    private String system_account_password;

    private final UserAuthenticatorClient userAuthenticatorClient;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SystemUserAuthenticationService(UserAuthenticatorClient userAuthenticatorClient,
                                           RetrieveUserDetailsService retrieveUserDetailsService,
                                           @Qualifier("lmLoanAccrualCacheManager") RedisTemplate<String, Object> redisTemplate) {
        this.userAuthenticatorClient = userAuthenticatorClient;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.redisTemplate = redisTemplate;
    }

    public String getSystemUserToken() {
        String cachedToken = (String) redisTemplate.opsForValue().get(SYSTEM_TOKEN_REDIS_KEY);
        if (cachedToken == null) {
            refreshSystemUserCredentials();
            cachedToken = (String) redisTemplate.opsForValue().get(SYSTEM_TOKEN_REDIS_KEY);
        }
        return cachedToken;
    }

    public UserProfileDto getSystemUserProfile() {
        Object raw = redisTemplate.opsForValue().get(SYSTEM_PROFILE_REDIS_KEY);
        if (raw instanceof UserProfileDto) {
            return (UserProfileDto) raw;
        }
        // GenericJackson2JsonRedisSerializer may deserialize as LinkedHashMap — convert explicitly
        if (raw != null) {
            return objectMapper.convertValue(raw, UserProfileDto.class);
        }

        // Profile can be missing if an earlier decode step failed.
        // Rebuild it from a valid token before giving up.
        String accessToken = getSystemUserToken();
        if (accessToken == null || accessToken.isBlank()) {
            throw new AuthenticationException("System token unavailable while attempting to retrieve system profile");
        }
        return decodeAndCacheSystemProfile(accessToken);
    }

    private void refreshSystemUserCredentials() {
        // Step 1: fetch the access token — if this fails, nothing can proceed
        String accessToken;
        try {
            UserLoginDto userLoginDto = UserLoginDto.builder()
                    .email(system_account_username)
                    .password(system_account_password)
                    .build();
            UserAuthResponseDto authResponse = userAuthenticatorClient.getAccessToken(userLoginDto).getBody();
            if (authResponse == null || authResponse.getAccess() == null || authResponse.getAccess().isBlank()) {
                throw new AuthenticationException("Authentication response did not include an access token");
            }
            accessToken = authResponse.getAccess();
        } catch (Exception e) {
            log.error("SystemUserAuthenticationService | refreshSystemUserCredentials | Failed to fetch system user token: {}", e.getLocalizedMessage());
            throw new AuthenticationException("Failed to fetch system user token: " + e.getLocalizedMessage());
        }

        // Step 2: store the token in Redis immediately — it is valid regardless of what happens next
        long ttlSeconds = extractTtlFromJwt(accessToken);
        redisTemplate.opsForValue().set(SYSTEM_TOKEN_REDIS_KEY, accessToken, Duration.ofSeconds(ttlSeconds));
        log.info("SystemUserAuthenticationService | refreshSystemUserCredentials | System token stored in Redis, TTL={}s", ttlSeconds);

        // Step 3: decode the token into a user profile — failure here does not invalidate the token
        try {
            decodeAndCacheSystemProfile(accessToken, ttlSeconds);
        } catch (Exception e) {
            log.error("SystemUserAuthenticationService | refreshSystemUserCredentials | Failed to decode system user profile — token is stored but profile is unavailable: {}", e.getLocalizedMessage());
            // Do not rethrow: callers that only need the token (getCurrentUserToken) will still work.
            // Callers that need the profile trigger a lazy rebuild in getSystemUserProfile().
        }
    }

    /**
     * Parses the JWT exp claim and returns TTL = exp - now - 60s buffer.
     * Falls back to DEFAULT_TTL_SECONDS if parsing fails.
     */
    private long extractTtlFromJwt(String token) {
        try {
            String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
            JsonNode claims = objectMapper.readTree(payload);
            long exp = claims.get("exp").asLong();
            long ttl = exp - Instant.now().getEpochSecond() - 60;
            // Never cache past token expiry. Keep at least 1 second when token is still usable.
            return Math.max(ttl, 1);
        } catch (Exception e) {
            log.warn("SystemUserAuthenticationService | extractTtlFromJwt | Could not parse JWT exp, defaulting to {}s: {}", DEFAULT_TTL_SECONDS, e.getMessage());
            return DEFAULT_TTL_SECONDS;
        }
    }

    private UserProfileDto decodeAndCacheSystemProfile(String accessToken) {
        long ttlSeconds = extractTtlFromJwt(accessToken);
        return decodeAndCacheSystemProfile(accessToken, ttlSeconds);
    }

    private UserProfileDto decodeAndCacheSystemProfile(String accessToken, long ttlSeconds) {
        DecodeDto decodeDto = new DecodeDto();
        decodeDto.setToken(accessToken);
        UserProfileDto userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto, accessToken);
        redisTemplate.opsForValue().set(SYSTEM_PROFILE_REDIS_KEY, userProfile, Duration.ofSeconds(ttlSeconds));
        log.info("SystemUserAuthenticationService | decodeAndCacheSystemProfile | System user profile stored in Redis");
        return userProfile;
    }
}
