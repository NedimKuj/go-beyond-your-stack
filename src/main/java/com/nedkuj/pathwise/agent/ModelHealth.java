package com.nedkuj.pathwise.agent;

import java.time.Duration;

/**
 * How one model the gateway asks is doing right now.
 *
 * @param tier {@link AnswerSource#LLM} for the main model, {@link AnswerSource#BACKUP_LLM} for the backup,
 *     {@link AnswerSource#GEMINI} for Gemini
 * @param consecutiveFailures failed calls in a row since the last success
 * @param pausedFor how long the breaker still skips this model; zero unless it is open
 */
public record ModelHealth(
        AnswerSource tier, String model, CircuitState circuit, int consecutiveFailures, Duration pausedFor) {
}
