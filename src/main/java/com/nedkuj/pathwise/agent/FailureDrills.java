package com.nedkuj.pathwise.agent;

import com.anthropic.core.JsonValue;
import com.anthropic.core.http.Headers;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

/**
 * Plays a {@link FailureDrill} in place of the provider call: throws the same SDK errors Anthropic
 * would, or returns the kind of bad answer a model can give, so the real handling runs on it. The
 * invented-skills answer comes from the task, so it has the shape that task expects.
 */
final class FailureDrills {

    private FailureDrills() {
    }

    /** @throws IllegalArgumentException for {@link FailureDrill#NONE}, which is not a drill */
    static ChatResponse play(FailureDrill drill, Duration timeout, String inventedAnswer) {
        return switch (drill) {
            case NONE -> throw new IllegalArgumentException("NONE is not a drill");
            case CLAUDE_DOWN, ALL_MODELS_OVERLOADED -> play(FailureDrill.OVERLOADED, timeout, inventedAnswer);
            case TIMEOUT -> hangPast(timeout);
            case BAD_KEY -> throw UnauthorizedException.builder()
                    .headers(Headers.builder().build())
                    .body(error("authentication_error", "invalid x-api-key (simulated)"))
                    .build();
            case RATE_LIMITED -> throw RateLimitException.builder()
                    .headers(Headers.builder().put("retry-after", "1").build())
                    .body(error("rate_limit_error", "Number of requests has exceeded your rate limit (simulated)"))
                    .build();
            case OVERLOADED -> throw OverloadedException.builder()
                    .statusCode(529)
                    .headers(Headers.builder().build())
                    .body(error("overloaded_error", "Overloaded (simulated)"))
                    .build();
            case MALFORMED_ANSWER -> answer("Sure! For that goal you should learn Java, Spring Boot and Kafka.");
            case INVENTED_SKILLS -> answer(inventedAnswer);
        };
    }

    /** Sleeps well past the timeout; the interpreter cancels the call long before this returns. */
    private static ChatResponse hangPast(Duration timeout) {
        try {
            Thread.sleep(timeout.multipliedBy(2));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new LlmCallException("the simulated slow call was cut off", false, null);
    }

    private static ChatResponse answer(String text) {
        var metadata = ChatGenerationMetadata.builder().finishReason("end_turn").build();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text), metadata)));
    }

    private static JsonValue error(String type, String message) {
        return JsonValue.from(Map.of("type", "error", "error", Map.of("type", type, "message", message)));
    }
}
