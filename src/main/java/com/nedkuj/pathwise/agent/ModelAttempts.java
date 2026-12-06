package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.agent.TierResult.ModelSignal;
import com.nedkuj.pathwise.agent.TierResult.Unusable;
import com.nedkuj.pathwise.agent.TierResult.Usable;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.resilience.InvocationRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOffExecution;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Asks one model for one task's answer: each attempt under its own timeout and inside the task's
 * deadline, the answer read and checked by the task, and another attempt with a growing wait when the
 * provider has a passing problem or the answer is rejected. Knows nothing of tiers or circuit breakers;
 * {@link LlmGateway} decides which model to ask and what a failure means for it.
 */
@Component
class ModelAttempts {

    private static final Logger log = LoggerFactory.getLogger(ModelAttempts.class);
    private static final int MAX_ERROR_DETAIL = 140;

    private final AgentProperties properties;
    private final ModelCaller caller;
    private final AnswerReader reader;
    private final TokenLedger ledger;
    private final AgentMetrics metrics;
    private final ExecutorService executor;

    ModelAttempts(
            AgentProperties properties,
            ModelCaller caller,
            AnswerReader reader,
            TokenLedger ledger,
            AgentMetrics metrics,
            @Qualifier("agentExecutor") ExecutorService executor) {
        this.properties = properties;
        this.caller = caller;
        this.reader = reader;
        this.ledger = ledger;
        this.metrics = metrics;
        this.executor = executor;
    }

    /**
     * Asks {@code tier} until it gives a usable answer, a failure is not worth retrying, the attempts
     * run out or the deadline would pass. Each failed attempt adds a line to {@code notices}.
     */
    <A, R> TierResult<R> ask(
            LlmTask<A, R> task, ModelTier tier, FailureDrill drill, Deadline deadline, List<String> notices) {
        var feedback = "";
        Failed<R> last = null;
        BackOffExecution backOff = backOff().start();
        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            var timeout = deadline.cap(properties.timeout());
            if (!timeout.isPositive()) {
                notices.add("No time was left in the %d-second budget for another attempt."
                        .formatted(properties.totalTimeout().toSeconds()));
                return last == null ? new Unusable<>(FallbackReason.TIMEOUT, ModelSignal.NONE) : last.unusable();
            }
            switch (timedAttempt(task, tier, feedback, drill, timeout)) {
                case Checked<R>(var value) -> {
                    return new Usable<>(value);
                }
                case Failed<R> failed -> {
                    log.warn("LLM task {} attempt {} of {} failed ({}): {}",
                            task.name(), attempt, properties.maxAttempts(), failed.failure(), failed.detail());
                    notices.add("LLM attempt %d of %d failed: %s."
                            .formatted(attempt, properties.maxAttempts(), failed.detail()));
                    last = failed;
                    if (!failed.failure().worthRetrying() || attempt == properties.maxAttempts()) {
                        return failed.unusable();
                    }
                    feedback = failed.failure() == Failure.INVALID_OUTPUT ? failed.detail() : "";
                    if (!waitBeforeRetry(failed, backOff, deadline, notices)) {
                        return failed.unusable();
                    }
                }
            }
        }
        return Objects.requireNonNull(last, "maxAttempts is at least 1").unusable();
    }

    /** A short, key-free description of a provider error, fit to show to the person. */
    static String describe(Throwable error) {
        var message = error.getMessage() == null ? "" : error.getMessage().strip().replaceAll("\\s+", " ");
        var detail = message.isEmpty()
                ? error.getClass().getSimpleName()
                : error.getClass().getSimpleName() + ": " + message;
        return detail.length() <= MAX_ERROR_DETAIL ? detail : detail.substring(0, MAX_ERROR_DETAIL - 1) + "…";
    }

    /**
     * Waits before the next attempt after a passing provider problem: as long as the provider asked,
     * else a growing, jittered pause. A rejected answer is retried at once, since the model is up.
     *
     * @return {@code false} when the wait would not fit in the time left, so it is not worth retrying
     */
    private boolean waitBeforeRetry(Failed<?> failed, BackOffExecution backOff, Deadline deadline, List<String> notices) {
        if (failed.failure() == Failure.INVALID_OUTPUT) {
            return true;
        }
        var wait = Objects.requireNonNullElseGet(failed.retryAfter(), () -> Duration.ofMillis(backOff.nextBackOff()));
        if (wait.compareTo(deadline.remaining()) >= 0) {
            notices.add("The provider asked to wait %d seconds, longer than the time left.".formatted(wait.toSeconds()));
            return false;
        }
        try {
            Thread.sleep(wait);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private ExponentialBackOff backOff() {
        var backoff = properties.backoff();
        var exponential = new ExponentialBackOff(backoff.initial().toMillis(), 2.0);
        exponential.setMaxInterval(backoff.max().toMillis());
        exponential.setJitter(backoff.initial().toMillis() / 2);
        return exponential;
    }

    private <A, R> Attempt<R> timedAttempt(
            LlmTask<A, R> task, ModelTier tier, String feedback, FailureDrill drill, Duration timeout) {
        var sample = metrics.attemptStarted();
        var result = attempt(task, tier, feedback, drill, timeout);
        metrics.attemptEnded(sample, task, tier, switch (result) {
            case Checked<R> checked -> "success";
            case Failed<R> failed -> failed.failure().name().toLowerCase(Locale.ROOT);
        });
        return result;
    }

    private <A, R> Attempt<R> attempt(
            LlmTask<A, R> task, ModelTier tier, String feedback, FailureDrill drill, Duration timeout) {
        // The schema is built before the clock starts, so a cold start never counts against the model.
        var converter = reader.converterFor(task.answerType());
        var future = executor.submit(() -> task.check(call(task, tier, converter, feedback, drill)));
        try {
            return new Checked<>(future.get(timeout.toMillis(), TimeUnit.MILLISECONDS));
        } catch (TimeoutException e) {
            future.cancel(true);
            return new Failed<>(Failure.TIMEOUT, "no answer within %s".formatted(seconds(timeout)), null);
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            return new Failed<>(Failure.TIMEOUT, "the request was interrupted", null);
        } catch (ExecutionException e) {
            return switch (e.getCause()) {
                case InvalidLlmOutputException invalid -> new Failed<>(Failure.INVALID_OUTPUT, invalid.getMessage(), null);
                case ModelRefusedException refused -> new Failed<>(Failure.REFUSED, refused.getMessage(), null);
                case InvocationRejectedException busy -> new Failed<>(Failure.BUSY,
                        "%d calls were running already".formatted(properties.maxConcurrentCalls()), null);
                case LlmCallException call when !call.retryable() -> new Failed<>(Failure.REJECTED, call.getMessage(), null);
                case LlmCallException call when call.rateLimited() ->
                        new Failed<>(Failure.RATE_LIMITED, call.getMessage(), call.retryAfter().orElse(null));
                case LlmCallException call ->
                        new Failed<>(Failure.PROVIDER_ERROR, call.getMessage(), call.retryAfter().orElse(null));
                case Throwable other -> new Failed<>(Failure.PROVIDER_ERROR, describe(other), null);
            };
        }
    }

    /**
     * One call to the provider, or the drill in its place, read into the task's answer type.
     *
     * @throws LlmCallException if the provider refuses or fails the call
     * @throws ModelRefusedException if the model declines to answer
     * @throws InvalidLlmOutputException if the answer is cut off, empty or not the JSON we asked for
     */
    private <A, R> A call(
            LlmTask<A, R> task, ModelTier tier, BeanOutputConverter<A> converter, String feedback, FailureDrill drill) {
        int maxTokens = task.maxOutputTokens(properties.maxOutputTokens());
        var userText = task.input();
        if (!feedback.isEmpty()) {
            userText += "\n\nYour previous answer was rejected: %s. Answer again, following the rules."
                    .formatted(feedback);
        }

        var response = drill == FailureDrill.NONE
                ? caller.call(tier, task.instructions() + "\n\n" + converter.getFormat(), userText, maxTokens)
                : caller.play(drill, properties.timeout(), task.inventedAnswer());

        if (response == null || response.getResult() == null) {
            throw new InvalidLlmOutputException("the model returned no answer");
        }
        ledger.record(task.name(), tier.model(), response.getMetadata().getUsage());
        return reader.read(response, converter, maxTokens);
    }

    private static String seconds(Duration duration) {
        return duration.toMillis() % 1000 == 0
                ? "%d seconds".formatted(duration.toSeconds())
                : "%.1f seconds".formatted(duration.toMillis() / 1000.0);
    }

    private enum Failure {
        TIMEOUT(false, FallbackReason.TIMEOUT, ModelSignal.DOWN),
        PROVIDER_ERROR(true, FallbackReason.PROVIDER_ERROR, ModelSignal.DOWN),
        RATE_LIMITED(true, FallbackReason.RATE_LIMITED, ModelSignal.DOWN),
        REJECTED(false, FallbackReason.REJECTED, ModelSignal.DOWN),
        INVALID_OUTPUT(true, FallbackReason.INVALID_ANSWER, ModelSignal.UP),
        REFUSED(false, FallbackReason.REFUSED, ModelSignal.UP),
        BUSY(false, FallbackReason.BUSY, ModelSignal.NONE);

        private final boolean worthRetrying;
        private final FallbackReason reason;
        private final ModelSignal signal;

        Failure(boolean worthRetrying, FallbackReason reason, ModelSignal signal) {
            this.worthRetrying = worthRetrying;
            this.reason = reason;
            this.signal = signal;
        }

        boolean worthRetrying() {
            return worthRetrying;
        }
    }

    /** The result of one call to the model. */
    private sealed interface Attempt<R> permits Checked, Failed {
    }

    private record Checked<R>(R value) implements Attempt<R> {
    }

    /** @param retryAfter how long the provider asked us to wait, or {@code null} when it did not say */
    private record Failed<R>(Failure failure, String detail, Duration retryAfter) implements Attempt<R> {

        <T> Unusable<T> unusable() {
            return new Unusable<>(failure.reason, failure.signal);
        }
    }
}
