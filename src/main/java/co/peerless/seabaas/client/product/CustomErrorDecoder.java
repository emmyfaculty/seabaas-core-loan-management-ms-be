package co.peerless.seabaas.client.product;

import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.exceptions.UnAuthorizedAccess;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Response;
import feign.Util;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

@Slf4j
public class CustomErrorDecoder implements ErrorDecoder {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public Exception decode(String methodKey, Response response) {
        String url = response.request() != null ? response.request().url() : "unknown-url";
        String reason = response.reason() != null ? response.reason() : "";

        String body = null;
        try {
            if (response.body() != null) {
                body = Util.toString(response.body().asReader(StandardCharsets.UTF_8));
            }
        } catch (IOException ignored) {
            // body remains null
        }
        String downstreamMessage = extractMessageFromBody(body);


        if (response.status() == HttpStatus.NOT_FOUND.value()) {
            // generic but informative for ANY 404
            String msg = buildMessage(
                    "Resource not found",
                    methodKey,
                    url,
                    downstreamMessage,
                    reason
            );
            return new NotFoundException(msg);
        }
        if (response.status() == HttpStatus.UNAUTHORIZED.value()){

            String msg = buildMessage(
                    "Unauthorized",
                    methodKey,
                    url,
                    downstreamMessage,
                    reason
            );
            return new UnAuthorizedAccess(msg);
        }
        if (response.status() == HttpStatus.REQUEST_TIMEOUT.value()){
            String msg = buildMessage(
                    "Request timed out",
                    methodKey,
                    url,
                    downstreamMessage,
                    reason
            );
            return new TimeoutException(msg);
        }
        // For other status codes, let Feign handle the error
        return new ErrorDecoder.Default().decode(methodKey, response);
    }

    private String buildMessage(String title, String methodKey, String url, String downstreamMessage, String reason) {
        StringBuilder sb = new StringBuilder();
        sb.append(title);

        // add context (super useful for support/debugging)
        sb.append(" [method=").append(methodKey).append("]");
        sb.append(" [url=").append(url).append("]");

        // prefer downstream message if present
        if (downstreamMessage != null && !downstreamMessage.isBlank()) {
            sb.append(" - ").append(downstreamMessage);
        } else if (reason != null && !reason.isBlank()) {
            sb.append(" - ").append(reason);
        }

        return sb.toString();
    }

    /**
     * Tries to extract "message" from typical downstream error bodies:
     * - { "message": "..." }
     * - your ErrorResponse: { "statusCode":..., "statusDesc":..., "message":"..." }
     */
    private String extractMessageFromBody(String body) {
        if (body == null || body.isBlank()) return null;

        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode msg = root.get("message");
            if (msg != null && !msg.isNull()) return msg.asText();
        } catch (Exception ignored) {
            // if not JSON, fall through
        }

        // If it’s plain text or unknown JSON
        return body.length() > 300 ? body.substring(0, 300) + "..." : body;
    }
}
