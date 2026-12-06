package com.nedkuj.pathwise.agent;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

/**
 * Settings under {@code pathwise.agent.*} for every task the AI coach puts to the LLM through {@link LlmGateway}.
 *
 * @param enabled whether to call the LLM at all; when off, every task goes straight to its fallback
 * @param timeout how long one LLM attempt may take before we give up on it
 * @param maxAttempts attempts per task, so a malformed or failed answer gets one more try
 * @param maxOutputTokens token cap on each answer, thinking included; a task whose answer grows with its
 *     input may raise it for its own calls
 * @param effort how hard the main model and Gemini think before they answer; thinking counts toward the token cap
 * @param maxSkills the most skills a goal mapped from free text may hold
 * @param drills whether callers may ask for a simulated LLM failure, for demos; off by default
 * @param circuitBreaker when to stop calling a model that keeps failing; each model has its own breaker
 * @param backupModel a second Claude model to ask when the main one fails or answers badly, before the
 *     built-in rules answer; blank to go straight to the rules
 * @param gemini Google's Gemini, asked after the Claude models and before the rules, when its key is set
 * @param totalTimeout how long one task may take over every attempt and model together, before the
 *     built-in rules answer; each attempt still stops at {@code timeout}
 * @param backoff how long to wait before another attempt after a passing provider problem
 * @param maxConcurrentCalls the most LLM calls running at once over every task and model; a call past
 *     that gets the built-in rules straight away
 * @param requestsPerMinute the most AI coach requests one profile may make in a minute; 0 for no limit
 * @param budget a cap on the tokens spent each day, and the price of each model, for the health page
 */
@Validated
@ConfigurationProperties("pathwise.agent")
public record AgentProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("15s") @NotNull Duration timeout,
        @DefaultValue("2") @Min(1) @Max(3) int maxAttempts,
        @DefaultValue("2000") @Min(100) @Max(8000) int maxOutputTokens,
        @DefaultValue("low") @NotNull Effort effort,
        @DefaultValue("10") @Min(1) @Max(20) int maxSkills,
        @DefaultValue("false") boolean drills,
        @DefaultValue @Valid @NotNull CircuitBreaker circuitBreaker,
        @DefaultValue("") String backupModel,
        @DefaultValue @Valid @NotNull Gemini gemini,
        @DefaultValue("30s") @NotNull Duration totalTimeout,
        @DefaultValue @Valid @NotNull Backoff backoff,
        @DefaultValue("8") @Min(1) @Max(100) int maxConcurrentCalls,
        @DefaultValue("30") @Min(0) int requestsPerMinute,
        @DefaultValue @Valid @NotNull Budget budget) {

    /** Whether a backup model is set. */
    public boolean hasBackupModel() {
        return StringUtils.hasText(backupModel);
    }

    /**
     * @param apiKey a Gemini API key from Google AI Studio; blank leaves Gemini out
     * @param model the Gemini model to ask
     */
    public record Gemini(@DefaultValue("") String apiKey, @DefaultValue("gemini-3.5-flash-lite") @NotBlank String model) {

        /** Whether a key is set, so Gemini can be asked. */
        public boolean hasApiKey() {
            return StringUtils.hasText(apiKey);
        }

        @Override
        public String toString() {
            return "Gemini[model=%s, apiKey=%s]".formatted(model, hasApiKey() ? "(set)" : "(blank)");
        }
    }

    /**
     * Waits between attempts start at {@code initial} and double each time, with some
     * random spread so many callers do not retry in step, up to {@code max}. A wait the provider asks
     * for in its {@code retry-after} header wins over these.
     */
    public record Backoff(
            @DefaultValue("500ms") @NotNull Duration initial,
            @DefaultValue("4s") @NotNull Duration max) {
    }

    /**
     * @param dailyTokens the most tokens, in and out, the AI coach may spend in a day before the
     *     built-in rules answer everything until midnight; 0 for no cap
     * @param prices what each model costs, by model name, to show the spend in dollars; a model left
     *     out shows tokens only
     */
    public record Budget(
            @DefaultValue("0") @Min(0) long dailyTokens,
            @DefaultValue Map<String, @Valid Price> prices) {

        public Budget {
            prices = prices == null ? Map.of() : Map.copyOf(prices);
        }

        /** Whether a daily cap is set. */
        public boolean capped() {
            return dailyTokens > 0;
        }
    }

    /** US dollars per million tokens. */
    public record Price(@NotNull @PositiveOrZero BigDecimal inputPerMillion, @NotNull @PositiveOrZero BigDecimal outputPerMillion) {
    }

    /** How much the main model may think before it answers. */
    public enum Effort {
        LOW,
        MEDIUM,
        HIGH
    }

    /**
     * @param failureThreshold tasks in a row that may fail to reach the LLM before we stop calling it
     * @param openFor how long to skip the LLM once tripped, before one trial call is let through
     */
    public record CircuitBreaker(
            @DefaultValue("3") @Min(1) int failureThreshold,
            @DefaultValue("60s") @NotNull Duration openFor) {
    }
}
