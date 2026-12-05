package com.nedkuj.pathwise.agent.bite;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.FallbackReason;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.agent.StubChatModel;
import com.nedkuj.pathwise.agent.TestGateways;
import com.nedkuj.pathwise.daily.BiteActivity;
import com.nedkuj.pathwise.daily.TodaysBite;
import com.nedkuj.pathwise.gap.GapReason;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.path.StepStatus;
import com.nedkuj.pathwise.resource.LessonKind;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The bite plan task through the real gateway on a stubbed model, and the lesson-plan fallback. */
class BitePlanTaskTest {

    private static final TodaysBite BITE = new TodaysBite(
            UUID.randomUUID(), LocalDate.parse("2026-12-07"), 20,
            new PathStep(new SkillRef(56, "Java"), Level.NONE, Level.BEGINNER, GapReason.GOAL, 20, List.of(),
                    StepStatus.TODO, null, null),
            3, 12,
            new BiteActivity("Records", URI.create("https://dev.java/learn/records/"), "dev.java",
                    "Write a Point record and print two equal points.", LessonKind.LESSON, 4, 13, 1, 1),
            0, false, 0, "Java: Records.", 40, LocalDate.parse("2027-02-01"), false);

    private static final String GOOD_ANSWER = """
            {"goal": "Write your first record and see what Java generates for you.",
             "steps": [{"minutes": 8, "action": "Read the Records chapter up to compact constructors."},
                       {"minutes": 10, "action": "Write a Point record with x and y, and print two equal points."},
                       {"minutes": 2, "action": "Compare it with a Kotlin data class in one line of notes."}],
             "doneWhen": "Running main prints two Points and true for equals."}
            """;

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final LlmGateway gateway = TestGateways.gateway(model, executor);

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void usesAPlanThatFitsTheSession() {
        model.answers(GOOD_ANSWER);

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.Answered.class, answered -> {
            var plan = (BitePlanDraft) answered.value();
            assertThat(plan.steps()).hasSize(3);
            assertThat(plan.doneWhen()).isEqualTo("Running main prints two Points and true for equals.");
        });
        assertThat(model.prompts().getFirst().getUserMessage().getText())
                .contains("Session length: 20 minutes", "Records", "Already knows: Kotlin (advanced)");
    }

    @Test
    void sendsAPlanLongerThanTheSessionBack() {
        model.answers(GOOD_ANSWER.replace("\"minutes\": 10", "\"minutes\": 30")).answers(GOOD_ANSWER);

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOf(LlmOutcome.Answered.class);
        assertThat(outcome.notices()).singleElement().asString()
                .contains("its steps take 40 minutes, more than the 20-minute session");
    }

    @Test
    void refusesLinksTheModelMadeUp() {
        var withLink = GOOD_ANSWER.replace("Read the Records chapter", "Read https://example.com/records");
        model.answers(withLink).answers(withLink);

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.FellBack.class,
                fellBack -> assertThat(fellBack.reason()).isEqualTo(FallbackReason.INVALID_ANSWER));
        assertThat(outcome.notices()).first().asString().contains("links to a web page");
        assertThat(outcome.notices()).last().isEqualTo("Used the lesson plan's own task instead.");
    }

    @Test
    void acceptsLocalAddressesOfTheAppTheyRun() {
        var local = GOOD_ANSWER
                .replace("Running main prints two Points and true for equals.",
                        "Open http://localhost:8080/ or run `curl http://127.0.0.1:8080/hello` and see the greeting.")
                .replace("Read the Records chapter", "Visit http://localhost:8080/your-endpoint after reading the chapter");
        model.answers(local);

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOf(LlmOutcome.Answered.class);
        assertThat(outcome.notices()).isEmpty();
    }

    @Test
    void aLocalhostLookalikeIsStillALink() {
        var lookalike = GOOD_ANSWER.replace("Read the Records chapter", "Read http://localhost.example.com/records");
        model.answers(lookalike).answers(lookalike);

        var outcome = gateway.ask(task(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOf(LlmOutcome.FellBack.class);
    }

    @Test
    void theInventedSkillsDrillIsCaughtByTheChecks() {
        var outcome = gateway.ask(task(), FailureDrill.INVENTED_SKILLS);

        assertThat(outcome).isInstanceOf(LlmOutcome.FellBack.class);
        assertThat(outcome.notices()).first().asString().contains("more than the 20-minute session");
        assertThat(model.prompts()).isEmpty();
    }

    @Test
    void theFallbackLaysOutTheLessonPlansOwnTask() {
        var plan = LessonPlanBite.of(BITE);

        assertThat(plan.steps()).extracting(BitePlanStep::minutes).containsExactly(7, 11, 2);
        assertThat(plan.steps().get(1).action()).isEqualTo("Write a Point record and print two equal points.");
        assertThat(plan.doneWhen()).contains("Records");
    }

    private static BitePlanTask task() {
        return new BitePlanTask(BITE, List.of("Kotlin (advanced)"));
    }
}
