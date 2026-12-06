package com.nedkuj.pathwise.agent.bite;

import static com.nedkuj.pathwise.agent.ProviderErrors.unauthorized;
import static com.nedkuj.pathwise.agent.bite.BitePlanTaskTest.BITE;
import static com.nedkuj.pathwise.agent.bite.BitePlanTaskTest.GOOD_ANSWER;
import static com.nedkuj.pathwise.support.Profiles.profile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.nedkuj.pathwise.agent.AgentPropertiesFixture;
import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.StubChatModel;
import com.nedkuj.pathwise.agent.TestGateways;
import com.nedkuj.pathwise.daily.DailyRoutineService;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The bite coach keeps a plan the model wrote for the day, and never one the rules wrote. */
class BiteCoachTest {

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final DailyRoutineService routines = mock(DailyRoutineService.class);
    private final ProfileService profiles = mock(ProfileService.class);
    private final BiteCoach coach = new BiteCoach(
            TestGateways.gateway(model, executor, AgentPropertiesFixture.properties(true, true)),
            routines, profiles, mock(SkillGraph.class));

    @BeforeEach
    void today() {
        given(routines.today(BITE.profileId())).willReturn(BITE);
        given(profiles.get(BITE.profileId())).willReturn(profile(new RoleGoal("java-backend")));
    }

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void keepsThePlanTheModelWroteForTheRestOfTheDay() {
        model.answers(GOOD_ANSWER);

        var first = coach.plan(BITE.profileId(), FailureDrill.NONE);
        var reload = coach.plan(BITE.profileId(), FailureDrill.NONE);

        assertThat(first).hasValueSatisfying(plan -> {
            assertThat(plan.provenance().source()).isEqualTo(AnswerSource.LLM);
            assertThat(plan.doneWhen()).isEqualTo("Running main prints two Points and true for equals.");
        });
        assertThat(reload).isEqualTo(first);
        assertThat(model.prompts()).hasSize(1);
    }

    @Test
    void asksAgainAfterTheRulesAnswered() {
        model.fails(unauthorized()).answers(GOOD_ANSWER);

        var rules = coach.plan(BITE.profileId(), FailureDrill.NONE);
        var retry = coach.plan(BITE.profileId(), FailureDrill.NONE);

        assertThat(rules).hasValueSatisfying(plan -> assertThat(plan.provenance().byLlm()).isFalse());
        assertThat(retry).hasValueSatisfying(plan -> assertThat(plan.provenance().byLlm()).isTrue());
    }

    @Test
    void aDrillNeverReadsOrFillsTheCache() {
        model.answers(GOOD_ANSWER);
        coach.plan(BITE.profileId(), FailureDrill.NONE);

        var drilled = coach.plan(BITE.profileId(), FailureDrill.MALFORMED_ANSWER);

        assertThat(drilled).hasValueSatisfying(plan -> assertThat(plan.provenance().byLlm()).isFalse());
    }
}
