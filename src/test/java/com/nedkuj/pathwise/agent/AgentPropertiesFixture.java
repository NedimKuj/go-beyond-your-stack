package com.nedkuj.pathwise.agent;

import java.time.Duration;

/** Agent settings for unit tests: a short timeout, a 300-token cap, a breaker that trips after 3 calls, no backup model. */
public final class AgentPropertiesFixture {

    private AgentPropertiesFixture() {
    }

    public static AgentProperties properties(boolean enabled, boolean drills) {
        return properties(enabled, drills, "");
    }

    /** Like {@link #properties(boolean, boolean)}, with a backup model asked after the main one. */
    public static AgentProperties properties(boolean enabled, boolean drills, String backupModel) {
        return new AgentProperties(
                enabled,
                Duration.ofMillis(500),
                2,
                300,
                AgentProperties.Effort.LOW,
                10,
                drills,
                new AgentProperties.CircuitBreaker(3, Duration.ofSeconds(60)),
                backupModel,
                new AgentProperties.Gemini("", "gemini-3.5-flash-lite"));
    }
}
