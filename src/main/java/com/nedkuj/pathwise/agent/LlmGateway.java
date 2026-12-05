package com.nedkuj.pathwise.agent;

import com.anthropic.errors.AnthropicServiceException;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * The one way the agent talks to the LLM. Every {@link LlmTask} gets the same guard rails: a timeout
 * on each attempt, a token cap, the answer checked by the task before it is used, one more attempt
 * with the reason when an answer is rejected or the provider has a passing problem, and a circuit
 * breaker shared by all tasks, since a provider that is down is down for all of them. When none of
 * that gives a usable answer, the outcome says why, and the caller answers with its own rules.
 */
@Service
public class LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(LlmGateway.class);
    private static final int MAX_ERROR_DETAIL = 140;

    private final ChatClient chat;
    private final boolean configured;
    private final LlmCircuitBreaker breaker;
    private final AgentProperties properties;
    private final ExecutorService executor;
    private final MeterRegistry meters;
    private final Map<Class<?>, BeanOutputConverter<?>> converters = new ConcurrentHashMap<>();

    LlmGateway(
            ChatClient.Builder chatClientBuilder,
            AnthropicConnectionProperties connection,
            LlmCircuitBreaker breaker,
            AgentProperties properties,
            @Qualifier("agentExecutor") ExecutorService executor,
            MeterRegistry meters) {
        this.chat = chatClientBuilder.build();
        this.configured = StringUtils.hasText(connection.getApiKey());
        this.breaker = breaker;
        this.properties = properties;
        this.executor = executor;
        this.meters = meters;
        Gauge.builder("pathwise.agent.circuit.open", breaker,
                        circuit -> circuit.state() == LlmCircuitBreaker.State.CLOSED ? 0 : 1)
                .description("1 while the LLM circuit breaker skips calls, else 0")
                .register(meters);
    }

    /**
     * Asks the LLM, or plays a simulated failure in place of the provider call.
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
        var outcome = askIfAvailable(task, drill, notices);
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);

        return switch (outcome) {
            case Usable<R>(var value) -> {
                count(task, AnswerSource.LLM, null);
                log.info("LLM task {} answered in {} ms (drill: {})", task.name(), millis, drill);
                yield new LlmOutcome.Answered<>(value, notices, millis);
            }
            case Unusable<R>(var reason) -> {
                notices.add(task.fallbackNote());
                count(task, AnswerSource.FALLBACK, reason);
                log.info("LLM task {} fell back ({}, drill: {}) after {} ms", task.name(), reason, drill, millis);
                yield new LlmOutcome.FellBack<>(reason, notices, millis);
            }
        };
    }

    private <A, R> Result<R> askIfAvailable(LlmTask<A, R> task, FailureDrill drill, List<String> notices) {
        // A drill never reaches the provider, so it runs even when the LLM is off or has no key.
        if (drill == FailureDrill.NONE && !properties.enabled()) {
            notices.add("The LLM is switched off.");
            return new Unusable<>(FallbackReason.SWITCHED_OFF);
        }
        if (drill == FailureDrill.NONE && !configured) {
            notices.add("No ANTHROPIC_API_KEY is set.");
            return new Unusable<>(FallbackReason.NO_API_KEY);
        }
        if (!breaker.tryAcquire()) {
            notices.add("Claude is paused for %d more seconds after %d failed calls in a row."
                    .formatted(Math.max(1, breaker.remainingOpen().toSeconds()), breaker.consecutiveFailures()));
            return new Unusable<>(FallbackReason.CIRCUIT_OPEN);
        }

        var result = askWithRetry(task, drill, notices);
        switch (result) {
            case Usable<R> usable -> breaker.recordSuccess();
            // The model answered, just badly: it is up, so the breaker should not trip on it.
            case Unusable<R>(var reason) when reason == FallbackReason.INVALID_ANSWER -> breaker.recordSuccess();
            case Unusable<R> unusable -> {
                breaker.recordFailure();
                if (breaker.state() == LlmCircuitBreaker.State.OPEN) {
                    log.warn("LLM circuit breaker opened after {} failed calls; skipping the LLM for {}",
                            breaker.consecutiveFailures(), properties.circuitBreaker().openFor());
                }
            }
        }
        return result;
    }

    private <A, R> Result<R> askWithRetry(LlmTask<A, R> task, FailureDrill drill, List<String> notices) {
        var feedback = "";
        var lastFailure = Failure.PROVIDER_ERROR;
        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            switch (attempt(task, feedback, drill)) {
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

    private <A, R> Attempt<R> attempt(LlmTask<A, R> task, String feedback, FailureDrill drill) {
        var timer = Timer.start(meters);
        var result = timedAttempt(task, feedback, drill);
        var outcome = switch (result) {
            case Checked<R> checked -> "success";
            case Failed<R>(var failure, var detail) -> failure.name().toLowerCase(Locale.ROOT);
        };
        timer.stop(Timer.builder("pathwise.agent.llm.attempts")
                .description("LLM calls made, by task and outcome")
                .tag("task", task.name())
                .tag("outcome", outcome)
                .register(meters));
        return result;
    }

    private <A, R> Attempt<R> timedAttempt(LlmTask<A, R> task, String feedback, FailureDrill drill) {
        var future = executor.submit(() -> task.check(call(task, feedback, drill)));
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
    private <A, R> A call(LlmTask<A, R> task, String feedback, FailureDrill drill) {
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
                    ? chat.prompt()
                            .messages(new SystemMessage(task.instructions() + "\n\n" + converter.getFormat()),
                                    new UserMessage(userText))
                            .options(ChatOptions.builder().maxTokens(properties.maxOutputTokens()))
                            .call()
                            .chatResponse()
                    : FailureDrills.play(drill, properties.timeout(), task.inventedAnswer());
        } catch (AnthropicServiceException e) {
            var detail = e.apiMessage().orElse(e.getClass().getSimpleName());
            throw new LlmCallException(
                    "the Anthropic API answered %d (%s)".formatted(e.statusCode(), detail),
                    isRetryable(e.statusCode()),
                    e);
        }

        if (response == null || response.getResult() == null) {
            throw new InvalidLlmOutputException("the model returned no answer");
        }
        if (response.hasFinishReasonCategory(FinishReasonCategory.TRUNCATED)) {
            throw new InvalidLlmOutputException(
                    "the answer hit the %d-token cap".formatted(properties.maxOutputTokens()));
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

    private void count(LlmTask<?, ?> task, AnswerSource source, FallbackReason reason) {
        Counter.builder("pathwise.agent.answers")
                .description("Agent questions answered, by task, who answered and why the fallback did")
                .tag("task", task.name())
                .tag("source", source.name().toLowerCase(Locale.ROOT))
                .tag("reason", reason == null ? "none" : reason.name().toLowerCase(Locale.ROOT))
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

    /** Rate limits, timeouts, conflicts and server errors can pass; other 4xx answers will not. */
    private static boolean isRetryable(int status) {
        return status == 408 || status == 409 || status == 429 || status >= 500;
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
