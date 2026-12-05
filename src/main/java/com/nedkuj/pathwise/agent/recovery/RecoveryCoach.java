package com.nedkuj.pathwise.agent.recovery;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.path.LearningPath;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Proposes a tighter plan after a missed week, for the person to accept or reject. Claude picks
 * which goal skills to drop or aim lower on, and code checks each change against the path and works
 * out what it saves. When Claude can't answer, the plan trims from the end of the path.
 */
@Service
public class RecoveryCoach {

    private final LlmGateway llm;
    private final ProfileService profiles;
    private final LearningPathService paths;
    private final GapAnalyzer analyzer;
    private final SkillGraph graph;

    RecoveryCoach(
            LlmGateway llm, ProfileService profiles, LearningPathService paths, GapAnalyzer analyzer, SkillGraph graph) {
        this.llm = llm;
        this.profiles = profiles;
        this.paths = paths;
        this.analyzer = analyzer;
        this.graph = graph;
    }

    /** @throws com.nedkuj.pathwise.agent.DrillsDisabledException if a drill is asked for while drills are off */
    public RecoveryProposal propose(UUID profileId, RecoveryRequest request, FailureDrill drill) {
        var options = options(profileId);
        int lost = request.missedWeeks() * options.hoursPerWeek();
        var outcome = llm.ask(new RecoveryTask(options, request.missedWeeks(), request.note()), drill);
        var draft = switch (outcome) {
            case LlmOutcome.Answered<RecoveryDraft> answered -> answered.value();
            case LlmOutcome.FellBack<RecoveryDraft> fellBack -> LatestFirstRecovery.plan(options, lost);
        };
        int before = options.hoursNow();
        int after = options.hoursWith(draft.actions());
        int perWeek = options.hoursPerWeek();
        return new RecoveryProposal(request.missedWeeks(), lost, draft.actions(), draft.message(), before, after,
                Math.ceilDiv(before, perWeek), Math.ceilDiv(after, perWeek), outcome.provenance());
    }

    /**
     * Applies an accepted plan in one replan.
     *
     * @throws InvalidRecoveryException if a change no longer fits the path
     */
    public LearningPath apply(UUID profileId, RecoveryApply plan) {
        var options = options(profileId);
        var actions = new ArrayList<RecoveryAction>();
        for (int skillId : plan.drop()) {
            actions.add(new RecoveryAction(graph.get(skillId).ref(), RecoveryKind.DROP, null, null, ""));
        }
        for (var requirement : plan.lower()) {
            actions.add(new RecoveryAction(
                    graph.get(requirement.skillId()).ref(), RecoveryKind.LOWER, null, requirement.level(), ""));
        }
        var problems = options.problemsWith(actions);
        if (!problems.isEmpty()) {
            throw new InvalidRecoveryException(problems);
        }
        var names = actions.stream().map(action -> action.skill().name()).collect(Collectors.joining(", "));
        profiles.tightenGoal(profileId, plan.drop(), plan.lower(), "Caught up by trimming " + names);
        return paths.path(profileId);
    }

    /** Takes an accepted plan back, from the Undo button. */
    public LearningPath undo(UUID profileId, List<Integer> restored, List<Integer> raised) {
        profiles.loosenGoal(profileId, restored, raised, "Recovery plan undone");
        return paths.path(profileId);
    }

    private RecoveryOptions options(UUID profileId) {
        return new RecoveryOptions(profiles.get(profileId), paths.todo(profileId), analyzer);
    }
}
