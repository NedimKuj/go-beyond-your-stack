package com.nedkuj.pathwise.agent;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatProperties;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.resilience.InvocationRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.util.backoff.BackOffExecution;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * The one way the agent talks to the LLM. Every {@link LlmTask} gets the same guard rails: a time
 * budget for the whole task and a timeout on each attempt, a token cap, the answer checked by the task
 * before it is used, more attempts with a growing wait when the provider has a passing problem or the
 * answer is rejected, and a circuit breaker per model, shared by all tasks, since a model that is down
 * is down for all of them.
 *
 * <p>Answers degrade in tiers: the main model first, then the backup Claude model when one is set,
 * then Gemini when its key is set, then the caller's own rules. A failure that holds for a whole
 * provider, such as a rejected key, skips that provider's other models but not the next provider's;
 * one that holds for Pathwise itself, such as the daily token budget, skips them all. The outcome says
 * which tier answered and why the ones before it did not.
 */
@Service
public class LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(LlmGateway.class);
    private static final int MAX_ERROR_DETAIL = 140;

    private final List<ModelTier> tiers;
    private final AgentProperties properties;
    private final ModelCaller caller;
    private final TokenLedger ledger;
    private final ExecutorService executor;
    private final MeterRegistry meters;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final Map<Class<?>, BeanOutputConverter<?>> converters = new ConcurrentHashMap<>();

    LlmGateway(
            ChatClient.Builder chatClientBuilder,
            AnthropicConnectionProperties connection,
            AnthropicChatProperties chatProperties,
            AgentProperties properties,
            ObjectProvider<GeminiModel> gemini,
            ModelCaller caller,
            TokenLedger ledger,
            Clock clock,
            @Qualifier("agentExecutor") ExecutorService executor,
            MeterRegistry meters,
            ApplicationEventPublisher events) {
        this.properties = properties;
        this.caller = caller;
        this.ledger = ledger;
        this.executor = executor;
        this.meters = meters;
        this.clock = clock;
        this.events = events;
        var claude = chatClientBuilder.build();
        boolean anthropicKeySet = StringUtils.hasText(connection.getApiKey());
        var tiers = new ArrayList<ModelTier>();
        tiers.add(new ModelTier(AnswerSource.LLM, Provider.ANTHROPIC, chatProperties.getModel(), claude,
                anthropicKeySet, new LlmCircuitBreaker(clock, properties)));
        if (properties.hasBackupModel()) {
            tiers.add(new ModelTier(AnswerSource.BACKUP_LLM, Provider.ANTHROPIC, properties.backupModel().strip(),
                    claude, anthropicKeySet, new LlmCircuitBreaker(clock, properties)));
        }
        gemini.ifAvailable(model -> tiers.add(new ModelTier(AnswerSource.GEMINI, Provider.GOOGLE, model.model(),
                model.chat(), true, new LlmCircuitBreaker(clock, properties))));
        this.tiers = List.copyOf(tiers);
        for (var tier : tiers) {
            Gauge.builder("pathwise.agent.circuit.open", tier.breaker(),
                            circuit -> circuit.state() == CircuitState.CLOSED ? 0 : 1)
                    .description("1 while a model's circuit breaker skips calls, else 0")
                    .tag("model", tier.model())
                    .register(meters);
        }
    }

    /**
     * Asks the main model, then each backup in turn, or plays a simulated failure in place of the provider call.
     *
     * @param drill a failure to simulate, or {@link FailureDrill#NONE} to call the provider
     * @throws DrillsDisabledException if a drill is asked for while drills are off
     */
    public <A, R> LlmOutcome<R> ask(LlmTask<A, R> task, FailureDrill drill) {
        if (drill != FailureDrill.NONE && !properties.drills()) {
            throw new DrillsDisabledException(drill);
        }
        var deadline = Deadline.in(properties.totalTimeout());
        var notices = new ArrayList<String>();
        FallbackReason missedBecause = null;
        var providersOut = EnumSet.noneOf(Provider.class);

        for (var tier : tiers) {
            if (providersOut.contains(tier.provider())) {
                continue;
            }
            var tierNotices = new ArrayList<String>();
            var result = askIfAvailable(task, tier, drill.on(tier.source()), deadline, tierNotices);
            notices.addAll(tier.isMain()
                    ? tierNotices
                    : tierNotices.stream().map(notice -> "Backup model %s: %s".formatted(tier.model(), notice)).toList());
            FallbackReason reason;
            switch (result) {
                case Usable<R>(var value) -> {
                    long millis = deadline.elapsedMillis();
                    count(task, tier.source(), missedBecause);
                    publish(task, tier.source(), tier.model(), missedBecause, millis, drill, notices);
                    log.info("LLM task {} answered by {} in {} ms (drill: {})", task.name(), tier.model(), millis, drill);
                    return new LlmOutcome.Answered<>(value, tier.source(), tier.model(), missedBecause, notices, millis);
                }
                case Unusable<R> unusable -> reason = unusable.reason();
            }
            missedBecause = Objects.requireNonNullElse(missedBecause, reason);
            if (reason.holdsForEveryModel() || deadline.passed()) {
                break;
            }
            if (!reason.anotherModelMayHelp()) {
                providersOut.add(tier.provider());
            }
        }

        long millis = deadline.elapsedMillis();
        count(task, AnswerSource.FALLBACK, missedBecause);
        publish(task, AnswerSource.FALLBACK, null, missedBecause, millis, drill, notices);
        notices.add(task.fallbackNote());
        log.info("LLM task {} fell back ({}, drill: {}) after {} ms", task.name(), missedBecause, drill, millis);
        return new LlmOutcome.FellBack<>(missedBecause, notices, millis);
    }

    /** Each model the gateway asks, main model first, with its circuit breaker's state. */
    public List<ModelHealth> models() {
        return tiers.stream()
                .map(tier -> new ModelHealth(tier.source(), tier.model(), tier.breaker().state(),
                        tier.breaker().consecutiveFailures(), tier.breaker().remainingOpen()))
                .toList();
    }

    /** The circuit breaker of one tier; empty when that tier is not set up. */
    Optional<LlmCircuitBreaker> breakerFor(AnswerSource source) {
        return tiers.stream().filter(tier -> tier.source() == source).map(ModelTier::breaker).findFirst();
    }

    private <A, R> Result<R> askIfAvailable(
            LlmTask<A, R> task, ModelTier tier, FailureDrill drill, Deadline deadline, List<String> notices) {
        // A drill never reaches the provider, so it runs even when the LLM is off or has no key.
        if (drill == FailureDrill.NONE && !properties.enabled()) {
            notices.add("The LLM is switched off.");
            return new Unusable<>(FallbackReason.SWITCHED_OFF, ModelSignal.NONE);
        }
        if (drill == FailureDrill.NONE && !tier.keySet()) {
            notices.add("No %s is set.".formatted(tier.provider().keyVariable()));
            return new Unusable<>(FallbackReason.NO_API_KEY, ModelSignal.NONE);
        }
        if (drill == FailureDrill.NONE && !ledger.withinBudget()) {
            var today = ledger.today();
            notices.add("Today's token budget is spent: %,d of %,d tokens.".formatted(today.spent(), today.cap()));
            return new Unusable<>(FallbackReason.BUDGET_SPENT, ModelSignal.NONE);
        }
        var breaker = tier.breaker();
        if (!breaker.tryAcquire()) {
            notices.add("%s is paused for %d more seconds after %d failed calls in a row."
                    .formatted(tier.provider().displayName(), Math.max(1, breaker.remainingOpen().toSeconds()), breaker.consecutiveFailures()));
            return new Unusable<>(FallbackReason.CIRCUIT_OPEN, ModelSignal.NONE);
        }

        Result<R> result;
        try {
            result = askWithRetry(task, tier, drill, deadline, notices);
        } catch (RuntimeException e) {
            // The breaker must always hear back after tryAcquire, or a half-open breaker waits forever.
            log.warn("LLM task {} failed unexpectedly", task.name(), e);
            notices.add("The LLM call failed unexpectedly: %s.".formatted(describe(e)));
            result = new Unusable<>(FallbackReason.PROVIDER_ERROR, ModelSignal.DOWN);
        }
        switch (result) {
            case Usable<R> usable -> breaker.recordSuccess();
            case Unusable<R>(var reason, var signal) -> {
                switch (signal) {
                    // The model answered, just not usefully: it is up, so the breaker should not trip on it.
                    case UP -> breaker.recordSuccess();
                    case DOWN -> {
                        breaker.recordFailure();
                        if (breaker.state() == CircuitState.OPEN) {
                            log.warn("LLM circuit breaker for {} opened after {} failed calls; skipping it for {}",
                                    tier.model(), breaker.consecutiveFailures(), properties.circuitBreaker().openFor());
                        }
                    }
                    // The call never reached the model, so it says nothing about the model's health.
                    case NONE -> breaker.release();
                }
            }
        }
        return result;
    }

    private <A, R> Result<R> askWithRetry(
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
            switch (attempt(task, tier, feedback, drill, timeout)) {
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

    private <A, R> Attempt<R> attempt(LlmTask<A, R> task, ModelTier tier, String feedback, FailureDrill drill, Duration timeout) {
        var timer = Timer.start(meters);
        var result = timedAttempt(task, tier, feedback, drill, timeout);
        var outcome = switch (result) {
            case Checked<R> checked -> "success";
            case Failed<R> failed -> failed.failure().name().toLowerCase(Locale.ROOT);
        };
        timer.stop(Timer.builder("pathwise.agent.llm.attempts")
                .description("LLM calls made, by task and outcome")
                .tag("task", task.name())
                .tag("model", tier.model())
                .tag("outcome", outcome)
                .publishPercentiles(0.5, 0.95)
                .register(meters));
        return result;
    }

    private <A, R> Attempt<R> timedAttempt(LlmTask<A, R> task, ModelTier tier, String feedback, FailureDrill drill, Duration timeout) {
        // The schema is built before the clock starts, so a cold start never counts against the model.
        var converter = converterFor(task.answerType());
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
     * One call to the provider, or the drill in its place, parsed into the task's answer type.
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
        if (response.hasFinishReasonCategory(FinishReasonCategory.FILTERED)) {
            throw new ModelRefusedException("the model declined to answer");
        }
        if (response.hasFinishReasonCategory(FinishReasonCategory.TRUNCATED)) {
            throw new InvalidLlmOutputException(
                    "the answer hit the %d-token cap".formatted(maxTokens));
        }
        var text = response.getResult().getOutput().getText();
        if (text == null || text.isBlank()) {
            throw new InvalidLlmOutputException("the model returned an empty answer");
        }
        A answer;
        try {
            answer = converter.convert(text);
        } catch (RuntimeException e) {
            throw new InvalidLlmOutputException("the answer is not valid JSON for the schema", e);
        }
        if (answer == null) {
            throw new InvalidLlmOutputException("the answer is empty JSON");
        }
        return answer;
    }

    @SuppressWarnings("unchecked") // the map only ever holds a converter under its own type
    private <A> BeanOutputConverter<A> converterFor(Class<A> type) {
        return (BeanOutputConverter<A>) converters.computeIfAbsent(type, BeanOutputConverter::new);
    }

    private void publish(
            LlmTask<?, ?> task, AnswerSource source, String model, FallbackReason missedBecause, long millis,
            FailureDrill drill, List<String> problems) {
        events.publishEvent(
                new AgentAnswer(clock.instant(), task.name(), source, model, missedBecause, millis, drill, problems));
    }

    private void count(LlmTask<?, ?> task, AnswerSource source, FallbackReason reason) {
        Counter.builder("pathwise.agent.answers")
                .description("Agent questions answered, by task, who answered and why the main model did not")
                .tag("task", task.name())
                .tag("source", source.name().toLowerCase(Locale.ROOT))
                .tag("reason", reason == null ? "none" : reason.name().toLowerCase(Locale.ROOT))
                .register(meters)
                .increment();
    }

    private static String seconds(Duration duration) {
        return duration.toMillis() % 1000 == 0
                ? "%d seconds".formatted(duration.toSeconds())
                : "%.1f seconds".formatted(duration.toMillis() / 1000.0);
    }

    /** A short, key-free description of a provider error, fit to show to the person. */
    private static String describe(Throwable error) {
        var message = error.getMessage() == null ? "" : error.getMessage().strip().replaceAll("\\s+", " ");
        var detail = message.isEmpty()
                ? error.getClass().getSimpleName()
                : error.getClass().getSimpleName() + ": " + message;
        return detail.length() <= MAX_ERROR_DETAIL ? detail : detail.substring(0, MAX_ERROR_DETAIL - 1) + "…";
    }

    /** The time one task has left, over every attempt and model. */
    private record Deadline(long startedNanos, long endNanos) {

        static Deadline in(Duration budget) {
            long now = System.nanoTime();
            return new Deadline(now, now + budget.toNanos());
        }

        Duration remaining() {
            return Duration.ofNanos(Math.max(0, endNanos - System.nanoTime()));
        }

        boolean passed() {
            return !remaining().isPositive();
        }

        /** The shorter of {@code timeout} and the time left. */
        Duration cap(Duration timeout) {
            var left = remaining();
            return left.compareTo(timeout) < 0 ? left : timeout;
        }

        long elapsedMillis() {
            return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
        }
    }

    /** What a failed call says about the model's health, for its circuit breaker. */
    private enum ModelSignal {
        /** The model answered, though not usefully. */
        UP,
        /** The model could not be reached or refused the key. */
        DOWN,
        /** The call never reached the model. */
        NONE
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

    /** The result of one call to the LLM. */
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

    /** Whether the LLM gave a usable answer, after any retries, or why it did not. */
    private sealed interface Result<R> permits Usable, Unusable {
    }

    private record Usable<R>(R value) implements Result<R> {
    }

    private record Unusable<R>(FallbackReason reason, ModelSignal signal) implements Result<R> {
    }
}
