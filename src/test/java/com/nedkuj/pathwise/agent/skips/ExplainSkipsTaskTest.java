package com.nedkuj.pathwise.agent.skips;

import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.agent.StubChatModel;
import com.nedkuj.pathwise.agent.TestGateways;
import com.nedkuj.pathwise.gap.HeadStart;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ExplainSkipsTaskTest {

    private static final HeadStart KOTLIN_TO_JAVA = new HeadStart(
            new SkillRef(JAVA, "Java"), new SkillRef(124, "Kotlin"), Level.ADVANCED, 32, 48, false,
            "Kotlin runs on the JVM and uses the same libraries.",
            List.of("Collections", "Generics"), List.of("Records", "Checked exceptions"));

    private static final String GOOD_ANSWER = """
            {"skills": [{"skillId": 56,
              "focusNotes": ["A `record Point(int x, int y) {}` replaces a data class.",
                             "A method that throws `IOException` must declare it; Kotlin never asks."],
              "watchOut": "Java types are nullable by default."}]}
            """;

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final LlmGateway gateway = TestGateways.gateway(model, executor);

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void explainsEachHeadStartInThePersonsTerms() {
        model.answers(GOOD_ANSWER);

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.Answered.class, answered -> {
            @SuppressWarnings("unchecked")
            var explained = (List<SkipExplanation>) answered.value();
            assertThat(explained).singleElement().satisfies(item -> {
                assertThat(item.headStart()).isEqualTo(KOTLIN_TO_JAVA);
                assertThat(item.coachNotes().focusNotes()).containsExactly(
                        "A `record Point(int x, int y) {}` replaces a data class.",
                        "A method that throws `IOException` must declare it; Kotlin never asks.");
                assertThat(item.coachNotes().watchOut()).isEqualTo("Java types are nullable by default.");
            });
        });
        assertThat(model.prompts().getFirst().getUserMessage().getText())
                .contains("skillId 56: Java, thanks to Kotlin (advanced)", "Focus topics: 1. Records; 2. Checked exceptions");
    }

    @Test
    void theTokenCapGrowsWithTheNumberOfSkillsToExplain() {
        var one = task();
        var five = new ExplainSkipsTask(List.of(KOTLIN_TO_JAVA, KOTLIN_TO_JAVA, KOTLIN_TO_JAVA, KOTLIN_TO_JAVA,
                KOTLIN_TO_JAVA), 6);

        assertThat(one.maxOutputTokens(2000)).isEqualTo(2000);
        assertThat(five.maxOutputTokens(2000)).isEqualTo(3300);
    }

    @Test
    void refusesNotesThatDoNotMatchTheFocusTopicsOneToOne() {
        var oneNote = GOOD_ANSWER.replace(
                "\"A method that throws `IOException` must declare it; Kotlin never asks.\"", "").replace(".\",", ".\"");
        model.answers(oneNote).answers(GOOD_ANSWER);

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOf(LlmOutcome.Answered.class);
        assertThat(outcome.notices()).singleElement().asString()
                .contains("Java needs exactly 2 focusNotes, one per focus topic, not 1");
    }

    @Test
    void refusesAnExplanationForASkillWithNoHeadStart() {
        model.answers(GOOD_ANSWER.replace("\"skillId\": 56", "\"skillId\": 80")).answers(GOOD_ANSWER);

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOf(LlmOutcome.Answered.class);
        assertThat(outcome.notices()).singleElement().asString().contains("skill id 80 has no head start");
    }

    @Test
    void theInventedSkillsDrillFallsBackToTheFactsAlone() {
        var outcome = gateway.ask(task(), FailureDrill.INVENTED_SKILLS);

        assertThat(outcome).isInstanceOf(LlmOutcome.FellBack.class);
        assertThat(outcome.notices()).last().isEqualTo("Showed the curated head-start facts without the coach's notes.");
        assertThat(SkipExplanation.factsOnly(List.of(KOTLIN_TO_JAVA))).singleElement().satisfies(item -> {
            assertThat(item.headStart()).isEqualTo(KOTLIN_TO_JAVA);
            assertThat(item.hasCoachNotes()).isFalse();
        });
    }

    private static ExplainSkipsTask task() {
        return new ExplainSkipsTask(List.of(KOTLIN_TO_JAVA), 5);
    }
}
