package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.goal.ProjectGoal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
 * A rejected answer gets one more try with the reason attached. When the LLM is off, too slow or
 * keeps failing, keyword matching on the role templates answers instead, and the response says so.
 */
@Service
public class GoalInterpreter {

    private static final Logger log = LoggerFactory.getLogger(GoalInterpreter.class);
    private static final int MAX_ERROR_DETAIL = 140;

    private final LlmGoalMapper llm;
    private final GoalDraftValidator validator;
    private final KeywordGoalMatcher fallback;
    private final AgentProperties properties;
    private final ExecutorService executor;

    GoalInterpreter(
            LlmGoalMapper llm,
            GoalDraftValidator validator,
            KeywordGoalMatcher fallback,
            AgentProperties properties,
            @Qualifier("agentExecutor") ExecutorService executor) {
        this.llm = llm;
        this.validator = validator;
        this.fallback = fallback;
        this.properties = properties;
        this.executor = executor;
    }

    /** @throws GoalNotUnderstoodException if neither the LLM nor the fallback finds a known skill */
    public GoalInterpretation interpret(String text) {
        var goalText = text.strip();
        long started = System.nanoTime();
        var notices = new ArrayList<String>();

        var fromLlm = askLlmIfAvailable(goalText, notices);
        if (fromLlm.isPresent()) {
            return result(goalText, InterpretationSource.LLM, fromLlm.get(), notices, started);
        }

        var fromKeywords = fallback.match(goalText);
        if (fromKeywords.isEmpty()) {
            log.info("Goal not understood by LLM or keywords: {}", notices);
            throw new GoalNotUnderstoodException(goalText, notices);
        }
        return result(goalText, InterpretationSource.FALLBACK, fromKeywords.get(), notices, started);
    }

    private Optional<SkillSelection> askLlmIfAvailable(String text, List<String> notices) {
        if (!properties.enabled()) {
            notices.add("The LLM is switched off, so your goal was matched by keywords.");
            return Optional.empty();
        }
        if (!llm.isConfigured()) {
            notices.add("No ANTHROPIC_API_KEY is set, so your goal was matched by keywords.");
            return Optional.empty();
        }
        var selection = askLlm(text, notices);
        if (selection.isEmpty()) {
            notices.add("Matched your goal by keywords instead.");
        }
        return selection;
    }

    private Optional<SkillSelection> askLlm(String text, List<String> notices) {
        var feedback = "";
        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            switch (attempt(text, feedback)) {
                case Mapped(var selection) -> {
                    return Optional.of(selection);
                }
                case Failed(var failure, var detail) -> {
                    log.warn("LLM attempt {} of {} failed ({}): {}",
                            attempt, properties.maxAttempts(), failure, detail);
                    notices.add("LLM attempt %d of %d failed: %s."
                            .formatted(attempt, properties.maxAttempts(), detail));
                    if (!failure.worthRetrying()) {
                        return Optional.empty();
                    }
                    feedback = failure == Failure.INVALID_OUTPUT ? detail : "";
                }
            }
        }
        return Optional.empty();
    }

    private Attempt attempt(String text, String feedback) {
        var future = executor.submit(() -> validator.validate(llm.map(text, feedback)));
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
            String text, InterpretationSource source, SkillSelection selection, List<String> notices, long started) {
        var allNotices = new ArrayList<>(notices);
        allNotices.addAll(selection.notices());
        var goal = new ProjectGoal(text, selection.skills().stream().map(SuggestedSkill::requirement).toList());
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        log.info("Goal mapped to {} skills by {} in {} ms", selection.skills().size(), source, millis);
        return new GoalInterpretation(
                text, source, selection.summary(), selection.skills(), goal, allNotices, millis);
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
        TIMEOUT(false),
        PROVIDER_ERROR(true),
        REJECTED(false),
        INVALID_OUTPUT(true);

        private final boolean worthRetrying;

        Failure(boolean worthRetrying) {
            this.worthRetrying = worthRetrying;
        }

        boolean worthRetrying() {
            return worthRetrying;
        }
    }

    private sealed interface Attempt permits Mapped, Failed {
    }

    private record Mapped(SkillSelection selection) implements Attempt {
    }

    private record Failed(Failure failure, String detail) implements Attempt {
    }
}
