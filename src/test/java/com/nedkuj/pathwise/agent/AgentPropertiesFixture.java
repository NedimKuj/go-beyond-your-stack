package com.nedkuj.pathwise.agent;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Agent settings for unit tests: a short timeout, a 300-token cap, a breaker that trips after 3 calls,
 * short backoff waits, no backup model, no rate or token limits. {@link #builder()} changes any of them.
 */
public final class AgentPropertiesFixture {

    private AgentPropertiesFixture() {
    }

    public static AgentProperties properties(boolean enabled, boolean drills) {
        return properties(enabled, drills, "");
    }

    /** Like {@link #properties(boolean, boolean)}, with a backup model asked after the main one. */
    public static AgentProperties properties(boolean enabled, boolean drills, String backupModel) {
        return builder().enabled(enabled).drills(drills).backupModel(backupModel).build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Test settings, starting from the defaults above. */
    public static final class Builder {

        private boolean enabled = true;
        private Duration timeout = Duration.ofMillis(500);
        private int maxAttempts = 2;
        private int maxSkills = 10;
        private AgentProperties.Effort effort = AgentProperties.Effort.LOW;
        private boolean drills = true;
        private int failureThreshold = 3;
        private String backupModel = "";
        private Duration totalTimeout = Duration.ofSeconds(5);
        private Duration backoffInitial = Duration.ofMillis(10);
        private Duration backoffMax = Duration.ofMillis(50);
        private int maxConcurrentCalls = 8;
        private int requestsPerMinute;
        private long dailyTokens;
        private final Map<String, AgentProperties.Price> prices = new HashMap<>();

        private Builder() {
        }

        public Builder enabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder maxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
            return this;
        }

        public Builder effort(AgentProperties.Effort effort) {
            this.effort = effort;
            return this;
        }

        public Builder maxSkills(int maxSkills) {
            this.maxSkills = maxSkills;
            return this;
        }

        public Builder drills(boolean drills) {
            this.drills = drills;
            return this;
        }

        public Builder failureThreshold(int failureThreshold) {
            this.failureThreshold = failureThreshold;
            return this;
        }

        public Builder backupModel(String backupModel) {
            this.backupModel = backupModel;
            return this;
        }

        public Builder totalTimeout(Duration totalTimeout) {
            this.totalTimeout = totalTimeout;
            return this;
        }

        public Builder backoff(Duration initial, Duration max) {
            this.backoffInitial = initial;
            this.backoffMax = max;
            return this;
        }

        public Builder maxConcurrentCalls(int maxConcurrentCalls) {
            this.maxConcurrentCalls = maxConcurrentCalls;
            return this;
        }

        public Builder requestsPerMinute(int requestsPerMinute) {
            this.requestsPerMinute = requestsPerMinute;
            return this;
        }

        public Builder dailyTokens(long dailyTokens) {
            this.dailyTokens = dailyTokens;
            return this;
        }

        public Builder price(String model, String inputPerMillion, String outputPerMillion) {
            prices.put(model, new AgentProperties.Price(new BigDecimal(inputPerMillion), new BigDecimal(outputPerMillion)));
            return this;
        }

        public AgentProperties build() {
            return new AgentProperties(
                    enabled,
                    timeout,
                    maxAttempts,
                    300,
                    effort,
                    maxSkills,
                    drills,
                    new AgentProperties.CircuitBreaker(failureThreshold, Duration.ofSeconds(60)),
                    backupModel,
                    new AgentProperties.Gemini("", "gemini-3.5-flash-lite"),
                    totalTimeout,
                    new AgentProperties.Backoff(backoffInitial, backoffMax),
                    maxConcurrentCalls,
                    requestsPerMinute,
                    new AgentProperties.Budget(dailyTokens, prices));
        }
    }
}
