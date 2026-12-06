package com.nedkuj.pathwise.agent;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Everything the gateway reports about itself: Micrometer meters for answers, attempts and breakers,
 * and an {@link AgentAnswer} event per answer for the AI coach health page.
 */
@Component
class AgentMetrics {

    private final MeterRegistry meters;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    AgentMetrics(MeterRegistry meters, Clock clock, ApplicationEventPublisher events) {
        this.meters = meters;
        this.clock = clock;
        this.events = events;
    }

    /** Gauges {@code tier}'s circuit breaker: 1 while it skips calls, else 0. */
    void watchBreaker(ModelTier tier) {
        Gauge.builder("pathwise.agent.circuit.open", tier.breaker(),
                        circuit -> circuit.state() == CircuitState.CLOSED ? 0 : 1)
                .description("1 while a model's circuit breaker skips calls, else 0")
                .tag("model", tier.model())
                .register(meters);
    }

    /** Starts timing one call to a model; hand the sample to {@link #attemptEnded}. */
    Timer.Sample attemptStarted() {
        return Timer.start(meters);
    }

    /** Records how long one call took and how it ended, such as {@code success} or {@code timeout}. */
    void attemptEnded(Timer.Sample sample, LlmTask<?, ?> task, ModelTier tier, String outcome) {
        sample.stop(Timer.builder("pathwise.agent.llm.attempts")
                .description("LLM calls made, by task and outcome")
                .tag("task", task.name())
                .tag("model", tier.model())
                .tag("outcome", outcome)
                .publishPercentiles(0.5, 0.95)
                .register(meters));
    }

    /**
     * Counts and publishes one answered task.
     *
     * @param model the model that answered, or {@code null} when the built-in rules did
     * @param missedBecause why the main model did not answer, or {@code null} when it did
     */
    void answered(LlmTask<?, ?> task, AnswerSource source, String model, FallbackReason missedBecause,
            long millis, FailureDrill drill, List<String> problems) {
        Counter.builder("pathwise.agent.answers")
                .description("Agent questions answered, by task, who answered and why the main model did not")
                .tag("task", task.name())
                .tag("source", source.name().toLowerCase(Locale.ROOT))
                .tag("reason", missedBecause == null ? "none" : missedBecause.name().toLowerCase(Locale.ROOT))
                .register(meters)
                .increment();
        events.publishEvent(
                new AgentAnswer(clock.instant(), task.name(), source, model, missedBecause, millis, drill, problems));
    }
}
