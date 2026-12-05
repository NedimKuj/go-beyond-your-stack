package com.nedkuj.pathwise.agent;

import java.time.Instant;

/**
 * Published by {@link LlmGateway} each time an agent question is settled, by a model or by the rules.
 *
 * @param model the model that answered; {@code null} when the rules did
 * @param missedBecause why the main model did not answer; {@code null} when it did
 * @param drill the failure drill played, or {@link FailureDrill#NONE}
 */
public record AgentAnswer(
        Instant at,
        String task,
        AnswerSource source,
        String model,
        FallbackReason missedBecause,
        long durationMillis,
        FailureDrill drill) {
}
