package com.nedkuj.pathwise.agent;

import java.time.Duration;

/** Agent settings for unit tests: a short timeout, a 300-token cap and a breaker that trips after 3 goals. */
public final class AgentPropertiesFixture {

    private AgentPropertiesFixture() {
    }

    public static AgentProperties properties(boolean enabled, boolean drills) {
        return new AgentProperties(
                enabled,
                Duration.ofMillis(500),
                2,
                300,
                10,
                drills,
                new AgentProperties.CircuitBreaker(3, Duration.ofSeconds(60)));
    }
}
