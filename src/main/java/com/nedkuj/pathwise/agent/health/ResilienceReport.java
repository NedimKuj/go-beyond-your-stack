package com.nedkuj.pathwise.agent.health;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.nedkuj.pathwise.agent.AgentAnswer;
import com.nedkuj.pathwise.agent.FallbackReason;
import com.nedkuj.pathwise.agent.ModelHealth;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * How the AI coach has held up since the app started: who answered, why the main model missed,
 * how each model is doing, and the latest answers. Built from the gateway's metrics.
 *
 * @param overall every task together
 * @param tasks one row per agent task that has been asked at least once
 * @param models the main model first, then the backup if one is set
 * @param misses why the main model did not answer, most common first
 * @param recent the latest answers, newest first
 */
public record ResilienceReport(
        Instant at,
        Tally overall,
        List<TaskTally> tasks,
        List<ModelPanel> models,
        List<Miss> misses,
        List<AgentAnswer> recent) {

    public ResilienceReport {
        tasks = List.copyOf(tasks);
        models = List.copyOf(models);
        misses = List.copyOf(misses);
        recent = List.copyOf(recent);
    }

    /** Whole seconds between an answer and this report, for "12 s ago" in the feed. */
    public long secondsAgo(AgentAnswer answer) {
        return Math.max(0, Duration.between(answer.at(), at).toSeconds());
    }

    /** Answers by tier. */
    public record Tally(long byMain, long byBackup, long byRules) {

        static final Tally NONE = new Tally(0, 0, 0);

        @JsonProperty
        public long total() {
            return byMain + byBackup + byRules;
        }

        /** Share of answers the built-in rules gave, 0 to 100: the fallback rate. */
        @JsonProperty
        public int rulesPercent() {
            return percent(byRules);
        }

        /** Share of answers a model gave, main or backup, 0 to 100. */
        public int modelPercent() {
            return total() == 0 ? 0 : 100 - rulesPercent();
        }

        public int backupPercent() {
            return percent(byBackup);
        }

        public int mainPercent() {
            return total() == 0 ? 0 : 100 - rulesPercent() - backupPercent();
        }

        Tally plus(Tally other) {
            return new Tally(byMain + other.byMain, byBackup + other.byBackup, byRules + other.byRules);
        }

        private int percent(long part) {
            return total() == 0 ? 0 : (int) Math.round(100.0 * part / total());
        }
    }

    public record TaskTally(String task, Tally tally) {
    }

    /**
     * One model's breaker and its calls so far.
     *
     * @param attempts calls made, each retry counted
     * @param succeeded calls that gave an answer the checks accepted
     */
    public record ModelPanel(ModelHealth health, long attempts, long succeeded, long meanMillis, long maxMillis) {

        /** Share of calls that gave a usable answer, 0 to 100; 0 before the first call. */
        @JsonProperty
        public int successPercent() {
            return attempts == 0 ? 0 : (int) Math.round(100.0 * succeeded / attempts);
        }
    }

    public record Miss(FallbackReason reason, long count) {
    }
}
