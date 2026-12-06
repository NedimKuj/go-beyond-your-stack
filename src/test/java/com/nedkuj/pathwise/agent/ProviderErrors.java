package com.nedkuj.pathwise.agent;

import com.anthropic.core.JsonValue;
import com.anthropic.core.http.Headers;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.google.genai.errors.ClientException;
import com.google.genai.errors.ServerException;
import java.util.Map;

/** The SDK errors Anthropic answers with, for stubbed models to throw. */
public final class ProviderErrors {

    private ProviderErrors() {
    }

    public static OverloadedException overloaded() {
        return OverloadedException.builder()
                .statusCode(529)
                .headers(Headers.builder().build())
                .body(error("overloaded_error", "Overloaded"))
                .build();
    }

    /** A 429 that asks us to wait {@code retryAfterSeconds} before the next call. */
    public static RateLimitException rateLimited(int retryAfterSeconds) {
        return RateLimitException.builder()
                .headers(Headers.builder().put("retry-after", Integer.toString(retryAfterSeconds)).build())
                .body(error("rate_limit_error", "Number of requests has exceeded your rate limit"))
                .build();
    }

    public static UnauthorizedException unauthorized() {
        return UnauthorizedException.builder()
                .headers(Headers.builder().build())
                .body(error("authentication_error", "invalid x-api-key"))
                .build();
    }

    /** Gemini refusing the key, wrapped the way Spring AI's Gemini model wraps it. */
    public static RuntimeException geminiUnauthorized() {
        return new RuntimeException("Failed to generate content",
                new ClientException(401, "UNAUTHENTICATED", "API key not valid"));
    }

    /** Gemini rate-limiting us, wrapped the way Spring AI's Gemini model wraps it. */
    public static RuntimeException geminiRateLimited() {
        return new RuntimeException("Failed to generate content",
                new ClientException(429, "RESOURCE_EXHAUSTED", "Quota exceeded"));
    }

    /** Gemini overloaded, wrapped the way Spring AI's Gemini model wraps it. */
    public static RuntimeException geminiUnavailable() {
        return new RuntimeException("Failed to generate content",
                new ServerException(503, "UNAVAILABLE", "The model is overloaded"));
    }

    private static JsonValue error(String type, String message) {
        return JsonValue.from(Map.of("type", "error", "error", Map.of("type", type, "message", message)));
    }
}
