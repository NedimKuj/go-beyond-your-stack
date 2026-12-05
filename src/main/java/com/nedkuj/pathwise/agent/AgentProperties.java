package com.nedkuj.pathwise.agent;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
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
 * @param maxOutputTokens token cap on each answer
 * @param maxSkills the most skills a goal mapped from free text may hold
 * @param drills whether callers may ask for a simulated LLM failure, for demos; off by default
 * @param circuitBreaker when to stop calling a model that keeps failing; each model has its own breaker
 * @param backupModel a second Claude model to ask when the main one fails or answers badly, before the
 *     built-in rules answer; blank to go straight to the rules
 */
@Validated
@ConfigurationProperties("pathwise.agent")
public record AgentProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("15s") @NotNull Duration timeout,
        @DefaultValue("2") @Min(1) @Max(3) int maxAttempts,
        @DefaultValue("700") @Min(100) @Max(4000) int maxOutputTokens,
        @DefaultValue("10") @Min(1) @Max(20) int maxSkills,
        @DefaultValue("false") boolean drills,
        @DefaultValue @Valid @NotNull CircuitBreaker circuitBreaker,
        @DefaultValue("") String backupModel) {

    /** Whether a backup model is set. */
    public boolean hasBackupModel() {
        return StringUtils.hasText(backupModel);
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
