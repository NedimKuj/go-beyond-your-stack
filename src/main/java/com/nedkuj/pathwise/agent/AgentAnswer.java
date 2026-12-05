package com.nedkuj.pathwise.agent;

import java.time.Instant;
import java.util.List;

/**
 * Published by {@link LlmGateway} each time an agent question is settled, by a model or by the rules.
 *
 * @param model the model that answered; {@code null} when the rules did
 * @param missedBecause why the main model did not answer; {@code null} when it did
 * @param drill the failure drill played, or {@link FailureDrill#NONE}
 * @param problems what went wrong on the way, word for word: each failed attempt with the check or
 *     error that failed it, such as "its steps take 30 minutes, more than the 25-minute session";
 *     empty when the first try was used
 */
public record AgentAnswer(
        Instant at,
        String task,
        AnswerSource source,
        String model,
        FallbackReason missedBecause,
        long durationMillis,
        FailureDrill drill,
        List<String> problems) {

    public AgentAnswer {
        problems = List.copyOf(problems);
    }
}
