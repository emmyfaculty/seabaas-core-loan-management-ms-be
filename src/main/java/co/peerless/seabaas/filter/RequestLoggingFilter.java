package co.peerless.seabaas.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final int MAX_BODY_LOG_SIZE = 1000;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(request);
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);

        Instant start = Instant.now();
        String method = request.getMethod();
        String uri = request.getRequestURI();
        String query = request.getQueryString();
        String endpoint = query != null ? uri + "?" + query : uri;
        String auth = maskAuthorization(request.getHeader("Authorization"));

        try {
            filterChain.doFilter(wrappedRequest, wrappedResponse);
        } finally {
            Instant end = Instant.now();
            double durationSec = (end.toEpochMilli() - start.toEpochMilli()) / 1000.0;

            String requestBody = readBody(wrappedRequest.getContentAsByteArray());
            String responseBody = readBody(wrappedResponse.getContentAsByteArray());

            log.info("method={} endpoint={} auth={} status={} start={} end={} duration={}s requestBody={} responseBody={}",
                    method, endpoint, auth, wrappedResponse.getStatus(),
                    start, end, durationSec, requestBody, responseBody);

            // must copy cached response bytes back to the real response stream
            wrappedResponse.copyBodyToResponse();
        }
    }

    private String readBody(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return "-";
        }
        String body = new String(bytes, StandardCharsets.UTF_8);
        if (body.length() > MAX_BODY_LOG_SIZE) {
            return body.substring(0, MAX_BODY_LOG_SIZE) + "...[truncated]";
        }
        return body;
    }

    private String maskAuthorization(String authHeader) {
        if (authHeader == null || authHeader.isBlank()) {
            return "none";
        }
        if (authHeader.toLowerCase().startsWith("bearer ")) {
            String token = authHeader.substring(7);
            String visible = token.substring(0, Math.min(8, token.length()));
            return "Bearer " + visible + "***";
        }
        int spaceIdx = authHeader.indexOf(' ');
        return spaceIdx > 0 ? authHeader.substring(0, spaceIdx) + " ***" : "***";
    }
}
