package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.goal.ProjectGoal;
import com.nedkuj.pathwise.skill.SkillGraph;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.ArrayList;
import java.util.Locale;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Turns a free-text goal ("backend dev at a fintech, coming from Kotlin") into skills from the graph.
 * The LLM gets the first go through {@link LlmGateway}, with its answer checked against the graph.
 * When the LLM is off, too slow, keeps failing or has been tripped by the circuit breaker, keyword
 * matching on the role templates answers instead, and the response says so and why.
 */
@Service
public class GoalInterpreter {

    private static final Logger log = LoggerFactory.getLogger(GoalInterpreter.class);

    private final LlmGateway llm;
    private final GoalDraftValidator validator;
    private final KeywordGoalMatcher fallback;
    private final MeterRegistry meters;
    private final String instructions;

    GoalInterpreter(
            LlmGateway llm,
            GoalDraftValidator validator,
            KeywordGoalMatcher fallback,
            SkillGraph graph,
            AgentProperties properties,
            MeterRegistry meters) {
        this.llm = llm;
        this.validator = validator;
        this.fallback = fallback;
        this.meters = meters;
        var catalog = graph.all().stream()
                .map(skill -> skill.id() + ": " + skill.name())
                .collect(Collectors.joining("\n"));
        this.instructions = GoalMappingTask.RULES.formatted(properties.maxSkills(), catalog);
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
        var goalText = text.strip();
        var outcome = llm.ask(new GoalMappingTask(instructions, goalText, validator), drill);
        return switch (outcome) {
            case LlmOutcome.Answered<SkillSelection> answered -> result(goalText, outcome.provenance(), answered.value());
            case LlmOutcome.FellBack<SkillSelection> fellBack -> fallback.match(goalText)
                    .map(selection -> result(goalText, outcome.provenance(), selection))
                    .orElseThrow(() -> notUnderstood(goalText, fellBack));
        };
    }

    private GoalNotUnderstoodException notUnderstood(String goalText, LlmOutcome.FellBack<SkillSelection> fellBack) {
        count(AnswerSource.FALLBACK, fellBack.reason(), "not_understood");
        log.info("Goal not understood by LLM or keywords ({}): {}", fellBack.reason(), fellBack.notices());
        return new GoalNotUnderstoodException(goalText, fellBack.notices());
    }

    private GoalInterpretation result(String text, Provenance provenance, SkillSelection selection) {
        var notices = new ArrayList<>(provenance.notices());
        notices.addAll(selection.notices());
        var goal = new ProjectGoal(text, selection.skills().stream().map(SuggestedSkill::requirement).toList());
        count(provenance.source(), provenance.fallbackReason(), "mapped");
        return new GoalInterpretation(text, provenance.source(), provenance.model(), provenance.fallbackReason(),
                selection.summary(),
                selection.skills(), goal, notices, provenance.durationMillis());
    }

    private void count(AnswerSource source, FallbackReason reason, String result) {
        Counter.builder("pathwise.agent.interpretations")
                .description("Free-text goals interpreted, by who answered and why the fallback did")
                .tag("source", source.name().toLowerCase(Locale.ROOT))
                .tag("reason", reason == null ? "none" : reason.name().toLowerCase(Locale.ROOT))
                .tag("result", result)
                .register(meters)
                .increment();
    }
}
