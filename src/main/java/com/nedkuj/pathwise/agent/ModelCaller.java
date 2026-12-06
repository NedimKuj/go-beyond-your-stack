package com.nedkuj.pathwise.agent;

import com.anthropic.core.http.Headers;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.OutputConfig;
import com.google.genai.errors.ApiException;
import java.time.Duration;
import java.util.Optional;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.stereotype.Component;

/**
 * Makes one call to one model, or plays a drill in its place, and turns each provider's own errors
 * into an {@link LlmCallException} that says whether another attempt could help and how long the
 * provider asked us to wait. {@link LlmGateway} decides what to do about them.
 *
 * <p>At most {@code pathwise.agent.max-concurrent-calls} real calls run at once, over every task and
 * model. A call past that is rejected straight away rather than queued, so a burst of requests turns
 * into quick answers from the built-in rules instead of a pile of calls the provider would throttle.
 */
@Component
class ModelCaller {

    private static final int MAX_RETRY_AFTER_SECONDS = 3600;

    private final AgentProperties properties;

    ModelCaller(AgentProperties properties) {
        this.properties = properties;
    }

    /**
     * Asks the model for real.
     *
     * @throws LlmCallException if the provider refuses or fails the call
     * @throws org.springframework.resilience.InvocationRejectedException if too many calls are running already
     */
    @ConcurrencyLimit(limitString = "${pathwise.agent.max-concurrent-calls:8}", policy = ConcurrencyLimit.ThrottlePolicy.REJECT)
    public ChatResponse call(ModelTier tier, String instructions, String input, int maxTokens) {
        try {
            // Messages rather than prompt templates, so braces typed by the user are never parsed.
            return tier.chat().prompt()
                    .messages(new SystemMessage(instructions), new UserMessage(input))
                    .options(optionsFor(tier, maxTokens))
                    .call()
                    .chatResponse();
        } catch (RuntimeException e) {
            throw translate(e);
        }
    }

    /**
     * Plays a drill in place of the call, through the same error translation as a real one.
     *
     * @throws LlmCallException for a drill that simulates a provider failure
     */
    ChatResponse play(FailureDrill drill, Duration timeout, String inventedAnswer) {
        try {
            return FailureDrills.play(drill, timeout, inventedAnswer);
        } catch (LlmCallException e) {
            throw e;
        } catch (RuntimeException e) {
            throw translate(e);
        }
    }

    /**
     * The main model thinks before it answers, and its thinking counts toward the cap, so it is told how
     * hard to think. The backup Claude model does not think unless asked, and rejects an effort setting.
     */
    ChatOptions.Builder<?> optionsFor(ModelTier tier, int maxTokens) {
        if (!tier.isMain()) {
            return ChatOptions.builder().model(tier.model()).maxTokens(maxTokens);
        }
        return AnthropicChatOptions.builder()
                .model(tier.model())
                .maxTokens(maxTokens)
                .effort(anthropicEffort(properties.effort()));
    }

    /** The provider's error as an {@link LlmCallException}, or the error itself when no provider sent it. */
    static RuntimeException translate(RuntimeException error) {
        if (error instanceof AnthropicServiceException anthropic) {
            var detail = anthropic.apiMessage().orElse(anthropic.getClass().getSimpleName());
            return new LlmCallException(
                    "the Anthropic API answered %d (%s)".formatted(anthropic.statusCode(), detail),
                    isRetryable(anthropic.statusCode()),
                    anthropic.statusCode() == 429,
                    retryAfter(anthropic.headers()).orElse(null),
                    anthropic);
        }
        // Spring AI wraps Gemini's own errors, so the status is found down the cause chain.
        return geminiError(error)
                .<RuntimeException>map(apiError -> new LlmCallException(
                        "the Gemini API answered %d (%s)".formatted(apiError.code(), apiError.status()),
                        isRetryable(apiError.code()),
                        apiError.code() == 429,
                        null,
                        error))
                .orElse(error);
    }

    /** The wait the provider asked for in its {@code retry-after} header, in whole seconds. */
    static Optional<Duration> retryAfter(Headers headers) {
        return headers.values("retry-after").stream()
                .findFirst()
                .map(String::strip)
                .filter(value -> value.matches("\\d{1,6}"))
                .map(Long::parseLong)
                .map(seconds -> Duration.ofSeconds(Math.min(seconds, MAX_RETRY_AFTER_SECONDS)));
    }

    /** Rate limits, timeouts, conflicts and server errors can pass; other 4xx answers will not. */
    static boolean isRetryable(int status) {
        return status == 408 || status == 409 || status == 429 || status >= 500;
    }

    private static Optional<ApiException> geminiError(Throwable error) {
        for (var cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ApiException apiError) {
                return Optional.of(apiError);
            }
        }
        return Optional.empty();
    }

    private static OutputConfig.Effort anthropicEffort(AgentProperties.Effort effort) {
        return switch (effort) {
            case LOW -> OutputConfig.Effort.LOW;
            case MEDIUM -> OutputConfig.Effort.MEDIUM;
            case HIGH -> OutputConfig.Effort.HIGH;
        };
    }
}
