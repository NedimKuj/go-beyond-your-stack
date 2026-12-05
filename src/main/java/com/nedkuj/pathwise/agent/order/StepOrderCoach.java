package com.nedkuj.pathwise.agent.order;

import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.agent.Provenance;
import com.nedkuj.pathwise.path.LearningPathPlanner;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.path.PathStep;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Lets a person argue with the order of their path. Claude defends the order or proposes a new one,
 * and the planner checks that the proposal keeps every prerequisite first. When Claude can't answer,
 * the prerequisite rules move the named step as far as they allow and say what held it back. Either
 * way it is a proposal: the path changes only when the person accepts it.
 */
@Service
public class StepOrderCoach {

    private final LlmGateway llm;
    private final LearningPathService paths;
    private final LearningPathPlanner planner;
    private final PrerequisiteOrderFallback fallback;

    StepOrderCoach(
            LlmGateway llm, LearningPathService paths, LearningPathPlanner planner, PrerequisiteOrderFallback fallback) {
        this.llm = llm;
        this.paths = paths;
        this.planner = planner;
        this.fallback = fallback;
    }

    /** @throws com.nedkuj.pathwise.agent.DrillsDisabledException if a drill is asked for while drills are off */
    public OrderProposal discuss(UUID profileId, String request, FailureDrill drill) {
        var todo = paths.todo(profileId);
        var text = request.strip();
        if (todo.size() < 2) {
            var reply = todo.isEmpty()
                    ? "Every step is done, so there is nothing left to put in order."
                    : "Only %s is left, so there is nothing to put in order.".formatted(todo.getFirst().skill().name());
            return proposal(text, todo, new OrderDecision(todo, reply),
                    new Provenance(AnswerSource.FALLBACK, null, List.of(), 0));
        }
        var outcome = llm.ask(new StepOrderTask(todo, text, planner), drill);
        var decision = switch (outcome) {
            case LlmOutcome.Answered<OrderDecision> answered -> answered.value();
            case LlmOutcome.FellBack<OrderDecision> fellBack -> fallback.answer(todo, text);
        };
        return proposal(text, todo, decision, outcome.provenance());
    }

    private static OrderProposal proposal(String text, List<PathStep> todo, OrderDecision decision, Provenance provenance) {
        var current = todo.stream().map(PathStep::skill).toList();
        var proposed = decision.proposed().stream().map(PathStep::skill).toList();
        return new OrderProposal(text, decision.reply(), !current.equals(proposed), current, proposed, provenance);
    }
}
