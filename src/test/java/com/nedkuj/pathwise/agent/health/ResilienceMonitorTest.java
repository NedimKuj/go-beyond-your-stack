package com.nedkuj.pathwise.agent.health;

import static com.nedkuj.pathwise.agent.ProviderErrors.overloaded;
import static com.nedkuj.pathwise.agent.ProviderErrors.unauthorized;
import static com.nedkuj.pathwise.agent.WordTask.GOOD;
import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.AgentAnswer;
import com.nedkuj.pathwise.agent.AgentProperties;
import com.nedkuj.pathwise.agent.AgentPropertiesFixture;
import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.CircuitState;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.FallbackReason;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.StubChatModel;
import com.nedkuj.pathwise.agent.TestGateways;
import com.nedkuj.pathwise.agent.WordTask;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Miss;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Tally;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The resilience report, read from a real gateway's metrics after scripted answers and failures. */
class ResilienceMonitorTest {

    private static final String BACKUP = "claude-haiku-4-5";

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-07T09:00:00Z"), ZoneOffset.UTC);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final AgentActivity activity = new AgentActivity();
    private final AgentProperties properties = AgentPropertiesFixture.builder()
            .backupModel(BACKUP)
            .price(TestGateways.MAIN_MODEL, "0.10", "0.50")
            .build();
    private final LlmGateway gateway = TestGateways.gateway(model, executor,
            properties, "test-key", clock, meters, event -> activity.record((AgentAnswer) event));
    private final ResilienceMonitor monitor =
            new ResilienceMonitor(gateway, meters, activity, TestGateways.ledger(clock, meters, properties), properties, clock);

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void addsUpTheTokensEachTaskSpentAndWhatTheyCost() {
        model.answers(GOOD, 1_000_000, 200_000).fails(overloaded()).fails(overloaded()).answers(GOOD, 400, 100);

        gateway.ask(new WordTask(), FailureDrill.NONE);
        gateway.ask(new WordTask(), FailureDrill.NONE);

        var spend = monitor.report().spend();
        assertThat(spend.tasks()).singleElement().satisfies(task -> {
            assertThat(task.task()).isEqualTo("word");
            assertThat(task.inputTokens()).isEqualTo(1_000_400);
            assertThat(task.outputTokens()).isEqualTo(200_100);
            assertThat(task.costUsd()).isEqualByComparingTo("0.20");
            assertThat(task.cost()).isEqualTo("$0.2000");
            assertThat(task.allPriced()).as("the backup model has no price set").isFalse();
        });
        assertThat(spend.total().totalTokens()).isEqualTo(1_200_500);
    }

    @Test
    void isEmptyBeforeTheFirstQuestion() {
        var report = monitor.report();

        assertThat(report.overall()).isEqualTo(new Tally(0, 0, 0));
        assertThat(report.overall().rulesPercent()).isZero();
        assertThat(report.tasks()).isEmpty();
        assertThat(report.misses()).isEmpty();
        assertThat(report.models()).extracting(panel -> panel.health().model())
                .containsExactly(TestGateways.MAIN_MODEL, BACKUP);
    }

    @Test
    void countsEachTierAndWhyTheMainModelMissed() {
        model.answers(GOOD)
                .fails(overloaded()).fails(overloaded()).answers(GOOD)
                .fails(unauthorized());

        for (int i = 0; i < 3; i++) {
            gateway.ask(new WordTask(), FailureDrill.NONE);
        }
        var report = monitor.report();

        assertThat(report.overall()).isEqualTo(new Tally(1, 1, 1));
        assertThat(report.overall().rulesPercent()).isEqualTo(33);
        assertThat(report.tasks()).singleElement().satisfies(task -> {
            assertThat(task.task()).isEqualTo("word");
            assertThat(task.tally().total()).isEqualTo(3);
        });
        assertThat(report.misses()).containsExactly(
                new Miss(FallbackReason.REJECTED, 1), new Miss(FallbackReason.PROVIDER_ERROR, 1));
    }

    @Test
    void reportsEachModelsCallsAndBreaker() {
        for (int i = 0; i < 3; i++) {
            model.fails(overloaded()).fails(overloaded()).answers(GOOD);
            gateway.ask(new WordTask(), FailureDrill.NONE);
        }

        var models = monitor.report().models();

        assertThat(models.getFirst().health().circuit()).isEqualTo(CircuitState.OPEN);
        assertThat(models.getFirst().health().consecutiveFailures()).isEqualTo(3);
        assertThat(models.getFirst().attempts()).isEqualTo(6);
        assertThat(models.getFirst().successPercent()).isZero();
        assertThat(models.getLast().health().circuit()).isEqualTo(CircuitState.CLOSED);
        assertThat(models.getLast().attempts()).isEqualTo(3);
        assertThat(models.getLast().successPercent()).isEqualTo(100);
    }

    @Test
    void eachAnswerSaysWhichCheckRejectedTheAttemptsBeforeIt() {
        model.answers(WordTask.INVENTED).answers(WordTask.INVENTED)
                .answers(WordTask.INVENTED).answers(WordTask.INVENTED);

        gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(monitor.report().recent()).singleElement().satisfies(answer -> {
            assertThat(answer.source()).isEqualTo(AnswerSource.FALLBACK);
            assertThat(answer.problems()).hasSize(4)
                    .first().asString().isEqualTo("LLM attempt 1 of 2 failed: \"invented\" is not a real word.");
            assertThat(answer.problems()).noneMatch(problem -> problem.equals(WordTask.FALLBACK_NOTE));
        });
    }

    @Test
    void listsTheLatestAnswersNewestFirst() {
        model.answers(GOOD).fails(unauthorized());
        gateway.ask(new WordTask(), FailureDrill.NONE);
        gateway.ask(new WordTask(), FailureDrill.NONE);
        gateway.ask(new WordTask(), FailureDrill.BAD_KEY);

        var recent = monitor.report().recent();

        assertThat(recent).extracting(answer -> answer.source())
                .containsExactly(AnswerSource.FALLBACK, AnswerSource.FALLBACK, AnswerSource.LLM);
        assertThat(recent.getFirst().drill()).isEqualTo(FailureDrill.BAD_KEY);
        assertThat(recent.getLast().model()).isEqualTo(TestGateways.MAIN_MODEL);
    }

    @Test
    void keepsOnlyTheLatestAnswers() {
        for (int i = 0; i < AgentActivity.KEPT + 5; i++) {
            gateway.ask(new WordTask(), FailureDrill.BAD_KEY);
        }

        assertThat(monitor.report().recent()).hasSize(AgentActivity.KEPT);
    }
}
