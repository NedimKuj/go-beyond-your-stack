package com.nedkuj.pathwise.agent;

import com.anthropic.core.JsonValue;
import com.anthropic.core.http.Headers;
import com.anthropic.errors.OverloadedException;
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

    /** Gemini overloaded, wrapped the way Spring AI's Gemini model wraps it. */
    public static RuntimeException geminiUnavailable() {
        return new RuntimeException("Failed to generate content",
                new ServerException(503, "UNAVAILABLE", "The model is overloaded"));
    }

    private static JsonValue error(String type, String message) {
        return JsonValue.from(Map.of("type", "error", "error", Map.of("type", type, "message", message)));
    }
}
