package com.nedkuj.pathwise.agent.recovery;

import static com.nedkuj.pathwise.support.Profiles.profile;
import static com.nedkuj.pathwise.support.TestCatalog.DOCKER;
import static com.nedkuj.pathwise.support.TestCatalog.GOALS;
import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.agent.StubChatModel;
import com.nedkuj.pathwise.agent.TestGateways;
import com.nedkuj.pathwise.gap.EffortEstimator;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.gap.HeadStartRules;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.path.LearningPathPlanner;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.skill.Level;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The recovery task through the real gateway on a stubbed model, and the trim-from-the-end fallback. */
class RecoveryTaskTest {

    private static final int MICROSERVICES = 71;
    private static final GapAnalyzer ANALYZER =
            new GapAnalyzer(GRAPH, GOALS, new EffortEstimator(), HeadStartRules.none(GRAPH));
    private static final Profile PROFILE = profile(new RoleGoal("java-backend"));
    private static final RecoveryOptions OPTIONS = new RecoveryOptions(
            PROFILE, new LearningPathPlanner().plan(ANALYZER.analyze(PROFILE)), ANALYZER);

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final LlmGateway gateway = TestGateways.gateway(model, executor);

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void usesAPlanThatSavesTimeWithinTheRules() {
        model.answers("""
                {"actions": [{"skillId": %d, "action": "DROP", "level": "", "why": "Least core to the role."}],
                 "message": "Drop Microservices for now; the rest of the role stays."}
                """.formatted(MICROSERVICES));

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.Answered.class, answered -> {
            var draft = (RecoveryDraft) answered.value();
            assertThat(draft.actions()).singleElement()
                    .satisfies(action -> assertThat(action.kind()).isEqualTo(RecoveryKind.DROP));
            assertThat(OPTIONS.hoursWith(draft.actions())).isLessThan(OPTIONS.hoursNow());
        });
        assertThat(model.prompts().getFirst().getUserMessage().getText())
                .contains("Missed: 1 week(s), about 10 hours", "id 71: Microservices (goal)");
    }

    @Test
    void refusesToDropASkillAnotherStepNeeds() {
        model.answers("""
                {"actions": [{"skillId": %d, "action": "DROP", "level": "", "why": "x"}], "message": "Drop Docker."}
                """.formatted(DOCKER)).answers("""
                {"actions": [{"skillId": %d, "action": "LOWER", "level": "BEGINNER", "why": "x"}], "message": "Aim lower."}
                """.formatted(JAVA));

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOf(LlmOutcome.Answered.class);
        assertThat(outcome.notices()).singleElement().asString()
                .contains("Docker can't be dropped: Microservices needs it");
    }

    @Test
    void refusesALevelThatIsNotLower() {
        model.answers("""
                {"actions": [{"skillId": %d, "action": "LOWER", "level": "EXPERT", "why": "x"}], "message": "m"}
                """.formatted(JAVA)).answers("""
                {"actions": [{"skillId": %d, "action": "LOWER", "level": "EXPERT", "why": "x"}], "message": "m"}
                """.formatted(JAVA));

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOf(LlmOutcome.FellBack.class);
        assertThat(outcome.notices()).first().asString().contains("Java can only be lowered");
        assertThat(outcome.notices()).last().isEqualTo("Proposed a plan from the path's own order instead.");
    }

    @Test
    void theFallbackTrimsFromTheEndUntilTheHoursAreBack() {
        var draft = LatestFirstRecovery.plan(OPTIONS, 10);

        assertThat(draft.actions()).isNotEmpty();
        assertThat(draft.actions().getFirst().skill().id()).isEqualTo(MICROSERVICES);
        assertThat(OPTIONS.problemsWith(draft.actions())).isEmpty();
        assertThat(OPTIONS.hoursNow() - OPTIONS.hoursWith(draft.actions())).isGreaterThanOrEqualTo(10);
    }

    @Test
    void loweringAGoalSkillShortensThePath() {
        var lower = new RecoveryAction(GRAPH.get(JAVA).ref(), RecoveryKind.LOWER, null, Level.BEGINNER, "");

        assertThat(OPTIONS.hoursWith(List.of(lower))).isLessThan(OPTIONS.hoursNow());
    }

    private static RecoveryTask task() {
        return new RecoveryTask(OPTIONS, 1, "");
    }
}
