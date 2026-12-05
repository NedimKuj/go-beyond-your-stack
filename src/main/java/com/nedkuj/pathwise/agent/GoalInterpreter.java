package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.goal.ProjectGoal;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Turns a free-text goal ("backend dev at a fintech, coming from Kotlin") into skills from the graph.
 * The LLM gets the first go, with a timeout, a token cap and its answer checked against the graph.
 * A rejected answer gets one more try with the reason attached. When the LLM is off, too slow, keeps
 * failing or has been tripped by the circuit breaker, keyword matching on the role templates answers
 * instead, and the response says so and why.
 */
@Service
public class GoalInterpreter {

    private static final Logger log = LoggerFactory.getLogger(GoalInterpreter.class);
    private static final int MAX_ERROR_DETAIL = 140;

    private final LlmGoalMapper llm;
    private final GoalDraftValidator validator;
    private final KeywordGoalMatcher fallback;
    private final LlmCircuitBreaker breaker;
    private final AgentProperties properties;
    private final ExecutorService executor;
    private final MeterRegistry meters;

    GoalInterpreter(
            LlmGoalMapper llm,
            GoalDraftValidator validator,
            KeywordGoalMatcher fallback,
            LlmCircuitBreaker breaker,
            AgentProperties properties,
            @Qualifier("agentExecutor") ExecutorService executor,
            MeterRegistry meters) {
        this.llm = llm;
        this.validator = validator;
        this.fallback = fallback;
        this.breaker = breaker;
        this.properties = properties;
        this.executor = executor;
        this.meters = meters;
        Gauge.builder("pathwise.agent.circuit.open", breaker,
                        circuit -> circuit.state() == LlmCircuitBreaker.State.CLOSED ? 0 : 1)
                .description("1 while the LLM circuit breaker skips calls, else 0")
                .register(meters);
    }

    /** @throws GoalNotUnderstoodException if neither the LLM nor the fallback finds a known skill */
    public GoalInterpretation interpret(String text) {
        return interpret(text, FailureDrill.NONE);
    }

    /**
     * Like {@link #interpret(String)}, but plays a simulated LLM failure in place of the provider call.
     *
     * @throws DrillsDisabledException if a drill is asked for while drills are off
     * @throws GoalNotUnderstoodException if neither the LLM nor the fallback finds a known skill
     */
    public GoalInterpretation interpret(String text, FailureDrill drill) {
        if (drill != FailureDrill.NONE && !properties.drills()) {
            throw new DrillsDisabledException(drill);
        }
        var goalText = text.strip();
        long started = System.nanoTime();
        var notices = new ArrayList<String>();

        return switch (askLlmIfAvailable(goalText, drill, notices)) {
            case Answered(var selection) -> result(goalText, null, selection, notices, started, drill);
            case Skipped(var reason) -> {
                var fromKeywords = fallback.match(goalText);
                if (fromKeywords.isEmpty()) {
                    count(InterpretationSource.FALLBACK, reason, "not_understood");
                    log.info("Goal not understood by LLM or keywords ({}): {}", reason, notices);
                    throw new GoalNotUnderstoodException(goalText, notices);
                }
                yield result(goalText, reason, fromKeywords.get(), notices, started, drill);
            }
        };
    }

    private LlmOutcome askLlmIfAvailable(String text, FailureDrill drill, List<String> notices) {
        // A drill never reaches the provider, so it runs even when the LLM is off or has no key.
        if (drill == FailureDrill.NONE && !properties.enabled()) {
            notices.add("The LLM is switched off, so your goal was matched by keywords.");
            return new Skipped(FallbackReason.SWITCHED_OFF);
        }
        if (drill == FailureDrill.NONE && !llm.isConfigured()) {
            notices.add("No ANTHROPIC_API_KEY is set, so your goal was matched by keywords.");
            return new Skipped(FallbackReason.NO_API_KEY);
        }
        if (!breaker.tryAcquire()) {
            notices.add("Claude is paused for %d more seconds after %d failed goals in a row, so your goal was matched by keywords."
                    .formatted(Math.max(1, breaker.remainingOpen().toSeconds()), breaker.consecutiveFailures()));
            return new Skipped(FallbackReason.CIRCUIT_OPEN);
        }

        var outcome = askLlm(text, drill, notices);
        switch (outcome) {
            case Answered answered -> breaker.recordSuccess();
            // The model answered, just badly: it is up, so the breaker should not trip on it.
            case Skipped(var reason) when reason == FallbackReason.INVALID_ANSWER -> breaker.recordSuccess();
            case Skipped skipped -> {
                breaker.recordFailure();
                if (breaker.state() == LlmCircuitBreaker.State.OPEN) {
                    log.warn("LLM circuit breaker opened after {} failed goals; skipping the LLM for {}",
                            breaker.consecutiveFailures(), properties.circuitBreaker().openFor());
                }
            }
        }
        if (outcome instanceof Skipped) {
            notices.add("Matched your goal by keywords instead.");
        }
        return outcome;
    }

    private LlmOutcome askLlm(String text, FailureDrill drill, List<String> notices) {
        var feedback = "";
        var lastFailure = Failure.PROVIDER_ERROR;
        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            switch (attempt(text, feedback, drill)) {
                case Mapped(var selection) -> {
                    return new Answered(selection);
                }
                case Failed(var failure, var detail) -> {
                    log.warn("LLM attempt {} of {} failed ({}): {}",
                            attempt, properties.maxAttempts(), failure, detail);
                    notices.add("LLM attempt %d of %d failed: %s."
                            .formatted(attempt, properties.maxAttempts(), detail));
                    lastFailure = failure;
                    if (!failure.worthRetrying()) {
                        return new Skipped(failure.reason());
                    }
                    feedback = failure == Failure.INVALID_OUTPUT ? detail : "";
                }
            }
        }
        return new Skipped(lastFailure.reason());
    }

    private Attempt attempt(String text, String feedback, FailureDrill drill) {
        var timer = Timer.start(meters);
        var result = timedAttempt(text, feedback, drill);
        var outcome = switch (result) {
            case Mapped mapped -> "success";
            case Failed(var failure, var detail) -> failure.name().toLowerCase(Locale.ROOT);
        };
        timer.stop(Timer.builder("pathwise.agent.llm.attempts")
                .description("LLM calls made to map a goal, by outcome")
                .tag("outcome", outcome)
                .register(meters));
        return result;
    }

    private Attempt timedAttempt(String text, String feedback, FailureDrill drill) {
        var future = executor.submit(() -> validator.validate(llm.map(text, feedback, drill)));
        try {
            return new Mapped(future.get(properties.timeout().toMillis(), TimeUnit.MILLISECONDS));
        } catch (TimeoutException e) {
            future.cancel(true);
            return new Failed(Failure.TIMEOUT,
                    "no answer within %d seconds".formatted(properties.timeout().toSeconds()));
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            return new Failed(Failure.TIMEOUT, "the request was interrupted");
        } catch (ExecutionException e) {
            return switch (e.getCause()) {
                case InvalidLlmOutputException invalid -> new Failed(Failure.INVALID_OUTPUT, invalid.getMessage());
                case LlmCallException call when !call.retryable() -> new Failed(Failure.REJECTED, call.getMessage());
                case LlmCallException call -> new Failed(Failure.PROVIDER_ERROR, call.getMessage());
                case Throwable other -> new Failed(Failure.PROVIDER_ERROR, describe(other));
            };
        }
    }

    private GoalInterpretation result(
            String text,
            FallbackReason reason,
            SkillSelection selection,
            List<String> notices,
            long started,
            FailureDrill drill) {
        var source = reason == null ? InterpretationSource.LLM : InterpretationSource.FALLBACK;
        var allNotices = new ArrayList<>(notices);
        allNotices.addAll(selection.notices());
        var goal = new ProjectGoal(text, selection.skills().stream().map(SuggestedSkill::requirement).toList());
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        count(source, reason, "mapped");
        log.info("Goal mapped to {} skills by {} (fallback reason: {}, drill: {}) in {} ms",
                selection.skills().size(), source, reason, drill, millis);
        return new GoalInterpretation(
                text, source, reason, selection.summary(), selection.skills(), goal, allNotices, millis);
    }

    private void count(InterpretationSource source, FallbackReason reason, String result) {
        Counter.builder("pathwise.agent.interpretations")
                .description("Free-text goals interpreted, by who answered and why the fallback did")
                .tag("source", source.name().toLowerCase(Locale.ROOT))
                .tag("reason", reason == null ? "none" : reason.name().toLowerCase(Locale.ROOT))
                .tag("result", result)
                .register(meters)
                .increment();
    }

    /** A short, key-free description of a provider error, fit to show to the person. */
    private static String describe(Throwable error) {
        var message = error.getMessage() == null ? "" : error.getMessage().strip().replaceAll("\\s+", " ");
        var detail = message.isEmpty()
                ? error.getClass().getSimpleName()
                : error.getClass().getSimpleName() + ": " + message;
        return detail.length() <= MAX_ERROR_DETAIL ? detail : detail.substring(0, MAX_ERROR_DETAIL - 1) + "…";
    }

    private enum Failure {
        TIMEOUT(false, FallbackReason.TIMEOUT),
        PROVIDER_ERROR(true, FallbackReason.PROVIDER_ERROR),
        REJECTED(false, FallbackReason.REJECTED),
        INVALID_OUTPUT(true, FallbackReason.INVALID_ANSWER);

        private final boolean worthRetrying;
        private final FallbackReason reason;

        Failure(boolean worthRetrying, FallbackReason reason) {
            this.worthRetrying = worthRetrying;
            this.reason = reason;
        }

        boolean worthRetrying() {
            return worthRetrying;
        }

        FallbackReason reason() {
            return reason;
        }
    }

    /** The result of one call to the LLM. */
    private sealed interface Attempt permits Mapped, Failed {
    }

    private record Mapped(SkillSelection selection) implements Attempt {
    }

    private record Failed(Failure failure, String detail) implements Attempt {
    }

    /** Whether the LLM answered a goal, after any retries, or why it did not. */
    private sealed interface LlmOutcome permits Answered, Skipped {
    }

    private record Answered(SkillSelection selection) implements LlmOutcome {
    }

    private record Skipped(FallbackReason reason) implements LlmOutcome {
    }
}
