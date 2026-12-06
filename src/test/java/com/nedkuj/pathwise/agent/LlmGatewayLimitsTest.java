package com.nedkuj.pathwise.agent;

import static com.nedkuj.pathwise.agent.ProviderErrors.geminiRateLimited;
import static com.nedkuj.pathwise.agent.ProviderErrors.overloaded;
import static com.nedkuj.pathwise.agent.ProviderErrors.rateLimited;
import static com.nedkuj.pathwise.agent.WordTask.GOOD;
import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.resilience.InvocationRejectedException;

/** The limits on one task: its time budget, waits between attempts, refusals, calls at once and the daily token budget. */
class LlmGatewayLimitsTest {

    private static final String BACKUP = "claude-haiku-4-5";

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final MutableClock clock = new MutableClock();
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void theWholeTaskStopsWhenItsTimeBudgetRunsOut() {
        model.hangsFor(Duration.ofMillis(400)).hangsFor(Duration.ofMillis(400)).answers(GOOD);
        var gateway = gateway(AgentPropertiesFixture.builder()
                .backupModel(BACKUP)
                .timeout(Duration.ofMillis(300))
                .totalTimeout(Duration.ofMillis(450)));

        var outcome = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.FellBack.class,
                fellBack -> assertThat(fellBack.reason()).isEqualTo(FallbackReason.TIMEOUT));
        assertThat(outcome.durationMillis()).isLessThan(1_000);
        assertThat(outcome.notices())
                .anyMatch(notice -> notice.equals("LLM attempt 1 of 2 failed: no answer within 0.3 seconds."))
                .as("the backup gets only what is left of the budget, not a full timeout")
                .anyMatch(notice -> notice.matches("Backup model .*: no answer within 0\\.[12] seconds\\.")
                        || notice.contains("No time was left"));
        assertThat(model.prompts()).hasSizeLessThanOrEqualTo(2);
    }

    @Test
    void waitsAsLongAsTheProviderAsksBeforeTryingAgain() {
        model.fails(rateLimited(1)).answers(GOOD);

        var outcome = gateway(AgentPropertiesFixture.builder()).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.Answered.class,
                answered -> assertThat(answered.source()).isEqualTo(AnswerSource.LLM));
        assertThat(outcome.durationMillis()).isGreaterThanOrEqualTo(1_000);
        assertThat(model.prompts()).hasSize(2);
    }

    @Test
    void movesToTheBackupWhenTheProviderAsksForALongerWaitThanIsLeft() {
        model.fails(rateLimited(60)).answers(GOOD);

        var outcome = gateway(AgentPropertiesFixture.builder().backupModel(BACKUP)).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.Answered.class, answered -> {
            assertThat(answered.source()).isEqualTo(AnswerSource.BACKUP_LLM);
            assertThat(answered.missedBecause()).isEqualTo(FallbackReason.RATE_LIMITED);
        });
        assertThat(outcome.durationMillis()).isLessThan(1_000);
        assertThat(outcome.notices()).anyMatch(notice -> notice.contains("asked to wait 60 seconds"));
    }

    @Test
    void backsOffBetweenAttemptsWhenTheProviderIsOverloaded() {
        model.fails(overloaded()).answers(GOOD);
        var gateway = gateway(AgentPropertiesFixture.builder().backoff(Duration.ofMillis(200), Duration.ofMillis(400)));

        var outcome = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().byLlm()).isTrue();
        assertThat(outcome.durationMillis()).isGreaterThanOrEqualTo(100);
    }

    @Test
    void aRefusalGoesStraightToTheNextModelAndDoesNotCountAgainstTheBreaker() {
        model.refuses().answers(GOOD);
        var gateway = gateway(AgentPropertiesFixture.builder().backupModel(BACKUP));

        var outcome = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.Answered.class, answered -> {
            assertThat(answered.source()).isEqualTo(AnswerSource.BACKUP_LLM);
            assertThat(answered.missedBecause()).isEqualTo(FallbackReason.REFUSED);
        });
        assertThat(model.prompts()).hasSize(2);
        assertThat(gateway.breakerFor(AnswerSource.LLM)).hasValueSatisfying(
                breaker -> assertThat(breaker.consecutiveFailures()).isZero());
    }

    @Test
    void aCallTurnedAwayForBeingBusyFallsBackAtOnceWithoutTouchingTheBreaker() {
        model.fails(new InvocationRejectedException("too many calls", new Object()));
        var gateway = gateway(AgentPropertiesFixture.builder().backupModel(BACKUP));

        var outcome = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.FellBack.class,
                fellBack -> assertThat(fellBack.reason()).isEqualTo(FallbackReason.BUSY));
        assertThat(model.prompts()).as("the backup is not asked, since the limit holds for every model").hasSize(1);
        assertThat(gateway.breakerFor(AnswerSource.LLM)).hasValueSatisfying(breaker -> {
            assertThat(breaker.state()).isEqualTo(CircuitState.CLOSED);
            assertThat(breaker.consecutiveFailures()).isZero();
        });
    }

    @Test
    void geminiRateLimitsCountAsRateLimits() {
        var gemini = new StubChatModel().fails(geminiRateLimited()).fails(geminiRateLimited());
        model.fails(overloaded()).fails(overloaded());
        var gateway = TestGateways.gateway(model, gemini, executor, AgentPropertiesFixture.builder().build(), "test-key");

        var outcome = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOf(LlmOutcome.FellBack.class);
        assertThat(outcome.notices()).anyMatch(notice -> notice.contains("the Gemini API answered 429"));
    }

    @Test
    void countsTheTokensEachCallSpends() {
        model.answers(GOOD, 120, 30);

        gateway(AgentPropertiesFixture.builder()).ask(new WordTask(), FailureDrill.NONE);

        assertThat(meters.get(TokenLedger.TOKENS).tag("task", "word").tag("direction", "input").counter().count())
                .isEqualTo(120);
        assertThat(meters.get(TokenLedger.TOKENS).tag("model", TestGateways.MAIN_MODEL).tag("direction", "output")
                .counter().count()).isEqualTo(30);
    }

    @Test
    void aResponseThatReportsNoTokensAddsNoRow() {
        model.answers(GOOD);

        gateway(AgentPropertiesFixture.builder()).ask(new WordTask(), FailureDrill.NONE);

        assertThat(meters.find(TokenLedger.TOKENS).counters()).isEmpty();
    }

    @Test
    void theBuiltInRulesAnswerOnceTodaysTokenBudgetIsSpent() {
        model.answers(GOOD, 90, 20);
        var gateway = gateway(AgentPropertiesFixture.builder().dailyTokens(100).backupModel(BACKUP));

        var first = gateway.ask(new WordTask(), FailureDrill.NONE);
        var second = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(first.provenance().byLlm()).isTrue();
        assertThat(second).isInstanceOfSatisfying(LlmOutcome.FellBack.class,
                fellBack -> assertThat(fellBack.reason()).isEqualTo(FallbackReason.BUDGET_SPENT));
        assertThat(second.notices()).anyMatch(notice -> notice.contains("110 of 100 tokens"));
        assertThat(model.prompts()).hasSize(1);
    }

    @Test
    void theTokenBudgetStartsAgainTheNextDay() {
        model.answers(GOOD, 90, 20).answers(GOOD);
        var gateway = gateway(AgentPropertiesFixture.builder().dailyTokens(100));
        gateway.ask(new WordTask(), FailureDrill.NONE);

        clock.advance(Duration.ofDays(1));
        var nextDay = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(nextDay.provenance().byLlm()).isTrue();
    }

    private LlmGateway gateway(AgentPropertiesFixture.Builder properties) {
        return TestGateways.gateway(model, executor, properties.build(), "test-key", clock, meters);
    }
}
