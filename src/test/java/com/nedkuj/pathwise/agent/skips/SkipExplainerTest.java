package com.nedkuj.pathwise.agent.skips;

import static com.nedkuj.pathwise.agent.ProviderErrors.unauthorized;
import static com.nedkuj.pathwise.agent.skips.ExplainSkipsTaskTest.GOOD_ANSWER;
import static com.nedkuj.pathwise.agent.skips.ExplainSkipsTaskTest.KOTLIN_TO_JAVA;
import static com.nedkuj.pathwise.support.Profiles.profile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.nedkuj.pathwise.agent.AgentPropertiesFixture;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.Provenance;
import com.nedkuj.pathwise.agent.StubChatModel;
import com.nedkuj.pathwise.agent.TestGateways;
import com.nedkuj.pathwise.gap.GapAnalysis;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.gap.HeadStart;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.profile.ProfileService;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The skip explainer keeps notes the model wrote until the head starts change, and never the rules' facts alone. */
class SkipExplainerTest {

    private static final UUID PROFILE = UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7");

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final ProfileService profiles = mock(ProfileService.class);
    private final GapAnalyzer analyzer = mock(GapAnalyzer.class);
    private final SkipExplainer explainer = new SkipExplainer(
            TestGateways.gateway(model, executor, AgentPropertiesFixture.properties(true, true)), profiles, analyzer);

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void keepsTheModelsNotesWhileTheHeadStartsStayTheSame() {
        headStarts(List.of(KOTLIN_TO_JAVA));
        model.answers(GOOD_ANSWER);

        var first = explainer.explain(PROFILE, FailureDrill.NONE);
        var again = explainer.explain(PROFILE, FailureDrill.NONE);

        assertThat(first.provenance().byLlm()).isTrue();
        assertThat(first.explanations()).singleElement()
                .satisfies(item -> assertThat(item.coachNotes()).isNotNull());
        assertThat(again).isSameAs(first);
        assertThat(model.prompts()).hasSize(1);
    }

    @Test
    void showsTheFactsAloneWhenTheModelFailsAndAsksAgainNextTime() {
        headStarts(List.of(KOTLIN_TO_JAVA));
        model.fails(unauthorized()).answers(GOOD_ANSWER);

        var facts = explainer.explain(PROFILE, FailureDrill.NONE);
        var notes = explainer.explain(PROFILE, FailureDrill.NONE);

        assertThat(facts.explanations()).singleElement().satisfies(item -> assertThat(item.coachNotes()).isNull());
        assertThat(notes.provenance().byLlm()).isTrue();
    }

    @Test
    void doesNotAskTheModelWithoutHeadStarts() {
        headStarts(List.of());

        var explained = explainer.explain(PROFILE, FailureDrill.NONE);

        assertThat(explained.explanations()).isEmpty();
        assertThat(explained.provenance()).isEqualTo(Provenance.rulesOnly());
        assertThat(model.prompts()).isEmpty();
    }

    @Test
    void aDrillSkipsTheKeptNotes() {
        headStarts(List.of(KOTLIN_TO_JAVA));
        model.answers(GOOD_ANSWER);
        explainer.explain(PROFILE, FailureDrill.NONE);

        var drilled = explainer.explain(PROFILE, FailureDrill.MALFORMED_ANSWER);

        assertThat(drilled.provenance().byLlm()).isFalse();
    }

    private void headStarts(List<HeadStart> headStarts) {
        var profile = profile(new RoleGoal("java-backend"));
        var analysis = mock(GapAnalysis.class);
        given(analysis.headStarts()).willReturn(headStarts);
        given(profiles.get(PROFILE)).willReturn(profile);
        given(analyzer.analyze(profile)).willReturn(analysis);
    }
}
