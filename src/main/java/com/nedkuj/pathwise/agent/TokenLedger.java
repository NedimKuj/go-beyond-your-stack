package com.nedkuj.pathwise.agent;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Component;

/**
 * Counts the tokens each call spends, by task, model and direction, and keeps today's total against
 * the daily cap in {@code pathwise.agent.budget.daily-tokens}. A call the model answered badly still
 * costs tokens, so every response counts, not just the usable ones.
 */
@Component
public class TokenLedger {

    /** The counter the health page reads, tagged {@code task}, {@code model} and {@code direction}. */
    public static final String TOKENS = "pathwise.agent.tokens";

    private final Clock clock;
    private final MeterRegistry meters;
    private final long dailyCap;

    private LocalDate day;
    private long spentToday;

    TokenLedger(Clock clock, MeterRegistry meters, AgentProperties properties) {
        this.clock = clock;
        this.meters = meters;
        this.dailyCap = properties.budget().dailyTokens();
        this.day = LocalDate.now(clock);
    }

    /** Adds one response's tokens; a response that reports none, such as a drill's, adds nothing. */
    void record(String task, String model, Usage usage) {
        if (usage == null) {
            return;
        }
        long input = tokens(usage.getPromptTokens());
        long output = tokens(usage.getCompletionTokens());
        if (input + output == 0) {
            return;
        }
        count(task, model, "input", input);
        count(task, model, "output", output);
        synchronized (this) {
            rollOver();
            spentToday += input + output;
        }
    }

    /** Whether the AI coach may still spend tokens today. Always true when no cap is set. */
    public synchronized boolean withinBudget() {
        rollOver();
        return dailyCap == 0 || spentToday < dailyCap;
    }

    /** Today's spend against the cap. */
    public synchronized DailySpend today() {
        rollOver();
        return new DailySpend(day, spentToday, dailyCap);
    }

    private void count(String task, String model, String direction, long tokens) {
        Counter.builder(TOKENS)
                .description("Tokens the AI coach spent, by task, model and direction")
                .baseUnit("tokens")
                .tag("task", task)
                .tag("model", model)
                .tag("direction", direction)
                .register(meters)
                .increment(tokens);
    }

    private void rollOver() {
        var today = LocalDate.now(clock);
        if (!today.equals(day)) {
            day = today;
            spentToday = 0;
        }
    }

    private static long tokens(Integer count) {
        return count == null ? 0 : Math.max(0, count);
    }

    /**
     * Tokens spent on one day.
     *
     * @param cap the daily cap, or 0 when there is none
     */
    public record DailySpend(LocalDate day, long spent, long cap) {

        public boolean capped() {
            return cap > 0;
        }

        /** Share of the cap spent, 0 to 100; 0 without a cap. */
        public int percent() {
            return cap == 0 ? 0 : (int) Math.min(100, Math.round(100.0 * spent / cap));
        }
    }
}
