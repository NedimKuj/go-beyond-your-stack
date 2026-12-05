package com.nedkuj.pathwise.agent;

import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.OutputConfig;
import com.google.genai.errors.ApiException;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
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
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatProperties;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * The one way the agent talks to the LLM. Every {@link LlmTask} gets the same guard rails: a timeout
 * on each attempt, a token cap, the answer checked by the task before it is used, one more attempt
 * with the reason when an answer is rejected or the provider has a passing problem, and a circuit
 * breaker per model, shared by all tasks, since a model that is down is down for all of them.
 *
 * <p>Answers degrade in tiers: the main model first, then the backup Claude model when one is set,
 * then Gemini when its key is set, then the caller's own rules. A failure that holds for a whole
 * provider, such as a rejected key, skips that provider's other models but not the next provider's.
 * The outcome says which tier answered and why the ones before it did not.
 */
@Service
public class LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(LlmGateway.class);
    private static final int MAX_ERROR_DETAIL = 140;

    private final List<Tier> tiers;
    private final AgentProperties properties;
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
            Clock clock,
            @Qualifier("agentExecutor") ExecutorService executor,
            MeterRegistry meters,
            ApplicationEventPublisher events) {
        this.properties = properties;
        this.executor = executor;
        this.meters = meters;
        this.clock = clock;
        this.events = events;
        var claude = chatClientBuilder.build();
        boolean anthropicKeySet = StringUtils.hasText(connection.getApiKey());
        var tiers = new ArrayList<Tier>();
        tiers.add(new Tier(AnswerSource.LLM, Provider.ANTHROPIC, chatProperties.getModel(), claude, anthropicKeySet,
                new LlmCircuitBreaker(clock, properties)));
        if (properties.hasBackupModel()) {
            tiers.add(new Tier(AnswerSource.BACKUP_LLM, Provider.ANTHROPIC, properties.backupModel().strip(), claude,
                    anthropicKeySet, new LlmCircuitBreaker(clock, properties)));
        }
        gemini.ifAvailable(model -> tiers.add(new Tier(AnswerSource.GEMINI, Provider.GOOGLE, model.model(),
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
        long started = System.nanoTime();
        var notices = new ArrayList<String>();
        FallbackReason missedBecause = null;
        var providersOut = EnumSet.noneOf(Provider.class);

        tiers:
        for (var tier : tiers) {
            if (providersOut.contains(tier.provider())) {
                continue;
            }
            var tierNotices = new ArrayList<String>();
            var result = askIfAvailable(task, tier, drill.on(tier.source()), tierNotices);
            notices.addAll(tier.source() == AnswerSource.LLM
                    ? tierNotices
                    : tierNotices.stream().map(notice -> "Backup model %s: %s".formatted(tier.model(), notice)).toList());
            switch (result) {
                case Usable<R>(var value) -> {
                    long millis = elapsedMillis(started);
                    count(task, tier.source(), missedBecause);
                    publish(task, tier.source(), tier.model(), missedBecause, millis, drill, notices);
                    log.info("LLM task {} answered by {} in {} ms (drill: {})", task.name(), tier.model(), millis, drill);
                    return new LlmOutcome.Answered<>(value, tier.source(), tier.model(), missedBecause, notices, millis);
                }
                case Unusable<R>(var reason) -> {
                    missedBecause = Objects.requireNonNullElse(missedBecause, reason);
                    if (reason == FallbackReason.SWITCHED_OFF) {
                        break tiers;
                    }
                    if (!reason.anotherModelMayHelp()) {
                        providersOut.add(tier.provider());
                    }
                }
            }
        }

        long millis = elapsedMillis(started);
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
        return tiers.stream().filter(tier -> tier.source() == source).map(Tier::breaker).findFirst();
    }

    private <A, R> Result<R> askIfAvailable(LlmTask<A, R> task, Tier tier, FailureDrill drill, List<String> notices) {
        // A drill never reaches the provider, so it runs even when the LLM is off or has no key.
        if (drill == FailureDrill.NONE && !properties.enabled()) {
            notices.add("The LLM is switched off.");
            return new Unusable<>(FallbackReason.SWITCHED_OFF);
        }
        if (drill == FailureDrill.NONE && !tier.keySet()) {
            notices.add("No %s is set.".formatted(tier.provider().keyVariable()));
            return new Unusable<>(FallbackReason.NO_API_KEY);
        }
        var breaker = tier.breaker();
        if (!breaker.tryAcquire()) {
            notices.add("%s is paused for %d more seconds after %d failed calls in a row."
                    .formatted(tier.provider().displayName(), Math.max(1, breaker.remainingOpen().toSeconds()), breaker.consecutiveFailures()));
            return new Unusable<>(FallbackReason.CIRCUIT_OPEN);
        }

        Result<R> result;
        try {
            result = askWithRetry(task, tier, drill, notices);
        } catch (RuntimeException e) {
            // The breaker must always hear back after tryAcquire, or a half-open breaker waits forever.
            log.warn("LLM task {} failed unexpectedly", task.name(), e);
            notices.add("The LLM call failed unexpectedly: %s.".formatted(describe(e)));
            result = new Unusable<>(FallbackReason.PROVIDER_ERROR);
        }
        switch (result) {
            case Usable<R> usable -> breaker.recordSuccess();
            // The model answered, just badly: it is up, so the breaker should not trip on it.
            case Unusable<R>(var reason) when reason == FallbackReason.INVALID_ANSWER -> breaker.recordSuccess();
            case Unusable<R> unusable -> {
                breaker.recordFailure();
                if (breaker.state() == CircuitState.OPEN) {
                    log.warn("LLM circuit breaker for {} opened after {} failed calls; skipping it for {}",
                            tier.model(), breaker.consecutiveFailures(), properties.circuitBreaker().openFor());
                }
            }
        }
        return result;
    }

    private <A, R> Result<R> askWithRetry(LlmTask<A, R> task, Tier tier, FailureDrill drill, List<String> notices) {
        var feedback = "";
        var lastFailure = Failure.PROVIDER_ERROR;
        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            switch (attempt(task, tier, feedback, drill)) {
                case Checked<R>(var value) -> {
                    return new Usable<>(value);
                }
                case Failed<R>(var failure, var detail) -> {
                    log.warn("LLM task {} attempt {} of {} failed ({}): {}",
                            task.name(), attempt, properties.maxAttempts(), failure, detail);
                    notices.add("LLM attempt %d of %d failed: %s."
                            .formatted(attempt, properties.maxAttempts(), detail));
                    lastFailure = failure;
                    if (!failure.worthRetrying()) {
                        return new Unusable<>(failure.reason());
                    }
                    feedback = failure == Failure.INVALID_OUTPUT ? detail : "";
                }
            }
        }
        return new Unusable<>(lastFailure.reason());
    }

    private <A, R> Attempt<R> attempt(LlmTask<A, R> task, Tier tier, String feedback, FailureDrill drill) {
        var timer = Timer.start(meters);
        var result = timedAttempt(task, tier, feedback, drill);
        var outcome = switch (result) {
            case Checked<R> checked -> "success";
            case Failed<R>(var failure, var detail) -> failure.name().toLowerCase(Locale.ROOT);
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

    private <A, R> Attempt<R> timedAttempt(LlmTask<A, R> task, Tier tier, String feedback, FailureDrill drill) {
        var future = executor.submit(() -> task.check(call(task, tier, feedback, drill)));
        try {
            return new Checked<>(future.get(properties.timeout().toMillis(), TimeUnit.MILLISECONDS));
        } catch (TimeoutException e) {
            future.cancel(true);
            return new Failed<>(Failure.TIMEOUT,
                    "no answer within %d seconds".formatted(properties.timeout().toSeconds()));
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            return new Failed<>(Failure.TIMEOUT, "the request was interrupted");
        } catch (ExecutionException e) {
            return switch (e.getCause()) {
                case InvalidLlmOutputException invalid -> new Failed<>(Failure.INVALID_OUTPUT, invalid.getMessage());
                case LlmCallException call when !call.retryable() -> new Failed<>(Failure.REJECTED, call.getMessage());
                case LlmCallException call -> new Failed<>(Failure.PROVIDER_ERROR, call.getMessage());
                case Throwable other -> new Failed<>(Failure.PROVIDER_ERROR, describe(other));
            };
        }
    }

    /**
     * One call to the provider, or the drill in its place, parsed into the task's answer type.
     *
     * @throws LlmCallException if the provider refuses or fails the call
     * @throws InvalidLlmOutputException if the answer is cut off, empty or not the JSON we asked for
     */
    private <A, R> A call(LlmTask<A, R> task, Tier tier, String feedback, FailureDrill drill) {
        int maxTokens = task.maxOutputTokens(properties.maxOutputTokens());
        var converter = converterFor(task.answerType());
        var userText = task.input();
        if (!feedback.isEmpty()) {
            userText += "\n\nYour previous answer was rejected: %s. Answer again, following the rules."
                    .formatted(feedback);
        }

        // Messages rather than prompt templates, so braces typed by the user are never parsed.
        ChatResponse response;
        try {
            response = drill == FailureDrill.NONE
                    ? tier.chat().prompt()
                            .messages(new SystemMessage(task.instructions() + "\n\n" + converter.getFormat()),
                                    new UserMessage(userText))
                            .options(optionsFor(tier, maxTokens))
                            .call()
                            .chatResponse()
                    : FailureDrills.play(drill, properties.timeout(), task.inventedAnswer());
        } catch (AnthropicServiceException e) {
            var detail = e.apiMessage().orElse(e.getClass().getSimpleName());
            throw new LlmCallException(
                    "the Anthropic API answered %d (%s)".formatted(e.statusCode(), detail),
                    isRetryable(e.statusCode()),
                    e);
        } catch (RuntimeException e) {
            // Spring AI wraps Gemini's own errors, so the status is found down the cause chain.
            throw geminiError(e)
                    .map(apiError -> new LlmCallException(
                            "the Gemini API answered %d (%s)".formatted(apiError.code(), apiError.status()),
                            isRetryable(apiError.code()),
                            e))
                    .orElseThrow(() -> e);
        }

        if (response == null || response.getResult() == null) {
            throw new InvalidLlmOutputException("the model returned no answer");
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

    /**
     * The main model thinks before it answers, and its thinking counts toward the cap, so it is told how
     * hard to think. The backup model does not think unless asked, and rejects an effort setting.
     */
    private ChatOptions.Builder<?> optionsFor(Tier tier, int maxTokens) {
        if (tier.source() != AnswerSource.LLM) {
            return ChatOptions.builder().model(tier.model()).maxTokens(maxTokens);
        }
        return AnthropicChatOptions.builder()
                .model(tier.model())
                .maxTokens(maxTokens)
                .effort(anthropicEffort(properties.effort()));
    }

    private static OutputConfig.Effort anthropicEffort(AgentProperties.Effort effort) {
        return switch (effort) {
            case LOW -> OutputConfig.Effort.LOW;
            case MEDIUM -> OutputConfig.Effort.MEDIUM;
            case HIGH -> OutputConfig.Effort.HIGH;
        };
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

    private static long elapsedMillis(long startedNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
    }

    /** A short, key-free description of a provider error, fit to show to the person. */
    private static String describe(Throwable error) {
        var message = error.getMessage() == null ? "" : error.getMessage().strip().replaceAll("\\s+", " ");
        var detail = message.isEmpty()
                ? error.getClass().getSimpleName()
                : error.getClass().getSimpleName() + ": " + message;
        return detail.length() <= MAX_ERROR_DETAIL ? detail : detail.substring(0, MAX_ERROR_DETAIL - 1) + "…";
    }

    private static Optional<ApiException> geminiError(Throwable error) {
        for (var cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ApiException apiError) {
                return Optional.of(apiError);
            }
        }
        return Optional.empty();
    }

    /** Rate limits, timeouts, conflicts and server errors can pass; other 4xx answers will not. */
    private static boolean isRetryable(int status) {
        return status == 408 || status == 409 || status == 429 || status >= 500;
    }

    /** One model the gateway can ask, in the order it asks them. */
    private record Tier(
            AnswerSource source, Provider provider, String model, ChatClient chat, boolean keySet,
            LlmCircuitBreaker breaker) {
    }

    /** A company whose models share one key, so a refused or missing key holds for all of them. */
    private enum Provider {
        ANTHROPIC("Claude", "ANTHROPIC_API_KEY"),
        GOOGLE("Gemini", "GEMINI_API_KEY");

        private final String displayName;
        private final String keyVariable;

        Provider(String displayName, String keyVariable) {
            this.displayName = displayName;
            this.keyVariable = keyVariable;
        }

        String displayName() {
            return displayName;
        }

        String keyVariable() {
            return keyVariable;
        }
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
    private sealed interface Attempt<R> permits Checked, Failed {
    }

    private record Checked<R>(R value) implements Attempt<R> {
    }

    private record Failed<R>(Failure failure, String detail) implements Attempt<R> {
    }

    /** Whether the LLM gave a usable answer, after any retries, or why it did not. */
    private sealed interface Result<R> permits Usable, Unusable {
    }

    private record Usable<R>(R value) implements Result<R> {
    }

    private record Unusable<R>(FallbackReason reason) implements Result<R> {
    }
}
