package com.nedkuj.pathwise.agent;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Settings under {@code pathwise.agent.*} for the LLM step that maps a free-text goal to skills.
 *
 * @param enabled whether to call the LLM at all; when off, every goal goes straight to the fallback
 * @param timeout how long one LLM attempt may take before we give up on it
 * @param maxAttempts attempts per goal, so a malformed or failed answer gets one more try
 * @param maxOutputTokens token cap on each answer
 * @param maxSkills the most skills a mapped goal may hold
 */
@Validated
@ConfigurationProperties("pathwise.agent")
public record AgentProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("15s") @NotNull Duration timeout,
        @DefaultValue("2") @Min(1) @Max(3) int maxAttempts,
        @DefaultValue("700") @Min(100) @Max(4000) int maxOutputTokens,
        @DefaultValue("10") @Min(1) @Max(20) int maxSkills) {
}
