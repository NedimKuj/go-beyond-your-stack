package com.nedkuj.pathwise.agent;

import static com.nedkuj.pathwise.agent.ProviderErrors.overloaded;
import static com.nedkuj.pathwise.agent.ProviderErrors.unauthorized;
import static com.nedkuj.pathwise.agent.WordTask.GOOD;
import static com.nedkuj.pathwise.agent.WordTask.INVENTED;
import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.models.messages.OutputConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatOptions;

/** The gateway's tiers: the main model, then the backup model, then the caller's own rules. */
class LlmGatewayTiersTest {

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
    void theMainModelAnswersWhenItCan() {
        model.answers(GOOD);

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isEqualTo(new LlmOutcome.Answered<>(
                "record", AnswerSource.LLM, TestGateways.MAIN_MODEL, null, List.of(), outcome.durationMillis()));
        assertThat(model.prompts()).singleElement()
                .satisfies(prompt -> assertThat(prompt.getOptions().getModel()).isEqualTo(TestGateways.MAIN_MODEL));
    }

    @Test
    void theBackupModelAnswersWhenTheMainOneIsOverloaded() {
        model.fails(overloaded()).fails(overloaded()).answers(GOOD);

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.Answered.class, answered -> {
            assertThat(answered.value()).isEqualTo("record");
            assertThat(answered.source()).isEqualTo(AnswerSource.BACKUP_LLM);
            assertThat(answered.model()).isEqualTo(BACKUP);
            assertThat(answered.missedBecause()).isEqualTo(FallbackReason.PROVIDER_ERROR);
        });
        assertThat(model.prompts()).extracting(prompt -> prompt.getOptions().getModel())
                .containsExactly(TestGateways.MAIN_MODEL, TestGateways.MAIN_MODEL, BACKUP);
        assertThat(outcome.provenance().byLlm()).isTrue();
        assertThat(outcome.provenance().byBackup()).isTrue();
        assertThat(meters.get("pathwise.agent.answers").tag("source", "backup_llm").tag("reason", "provider_error")
                .counter().count()).isEqualTo(1);
    }

    @Test
    void onlyTheMainModelIsToldHowHardToThinkSinceTheBackupRejectsAnEffort() {
        model.fails(overloaded()).fails(overloaded()).answers(GOOD);

        gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(model.prompts().getFirst().getOptions()).isInstanceOfSatisfying(AnthropicChatOptions.class,
                options -> assertThat(options.getOutputConfig()).isNotNull()
                        .satisfies(config -> assertThat(config.effort()).contains(OutputConfig.Effort.LOW)));
        assertThat(model.prompts().getLast().getOptions()).isInstanceOfSatisfying(AnthropicChatOptions.class,
                options -> {
                    assertThat(options.getModel()).isEqualTo(BACKUP);
                    assertThat(options.getOutputConfig()).isNull();
                });
    }

    @Test
    void theBackupModelGetsAChanceWhenTheMainOneKeepsInventing() {
        model.answers(INVENTED).answers(INVENTED).answers(GOOD);

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.BACKUP_LLM);
        assertThat(outcome.provenance().fallbackReason()).isEqualTo(FallbackReason.INVALID_ANSWER);
        assertThat(outcome.notices()).hasSize(2).allSatisfy(notice -> assertThat(notice).contains("not a real word"));
    }

    @Test
    void aRejectedKeyGoesStraightToTheRulesSinceEveryModelSharesTheKey() {
        model.fails(unauthorized());

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.FellBack.class,
                fellBack -> assertThat(fellBack.reason()).isEqualTo(FallbackReason.REJECTED));
        assertThat(model.prompts()).hasSize(1);
    }

    @Test
    void theRulesAnswerWithTheMainModelsReasonWhenBothModelsFail() {
        model.fails(overloaded()).fails(overloaded()).fails(overloaded()).fails(overloaded());

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.FALLBACK);
        assertThat(outcome.provenance().fallbackReason()).isEqualTo(FallbackReason.PROVIDER_ERROR);
        assertThat(outcome.notices()).hasSize(5);
        assertThat(outcome.notices().get(2)).startsWith("Backup model claude-haiku-4-5: LLM attempt 1 of 2 failed");
        assertThat(outcome.notices()).last().isEqualTo(WordTask.FALLBACK_NOTE);
    }

    @Test
    void eachModelHasItsOwnCircuitBreaker() {
        var gateway = gateway(true);
        for (int i = 0; i < 3; i++) {
            model.fails(overloaded()).fails(overloaded()).answers(GOOD);
            gateway.ask(new WordTask(), FailureDrill.NONE);
        }
        model.answers(GOOD);

        var outcome = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(gateway.breakerFor(AnswerSource.LLM).orElseThrow().state()).isEqualTo(CircuitState.OPEN);
        assertThat(gateway.breakerFor(AnswerSource.BACKUP_LLM).orElseThrow().state())
                .isEqualTo(CircuitState.CLOSED);
        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.BACKUP_LLM);
        assertThat(outcome.provenance().fallbackReason()).isEqualTo(FallbackReason.CIRCUIT_OPEN);
        assertThat(model.prompts()).last()
                .satisfies(prompt -> assertThat(prompt.getOptions().getModel()).isEqualTo(BACKUP));
    }

    @Test
    void aDrillHitsOnlyTheMainModelSoTheBackupCanShowItTakesOver() {
        model.answers(GOOD);

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.OVERLOADED);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.BACKUP_LLM);
        assertThat(model.prompts()).singleElement()
                .satisfies(prompt -> assertThat(prompt.getOptions().getModel()).isEqualTo(BACKUP));
    }

    @Test
    void theAllModelsDrillTakesDownTheBackupToo() {
        var outcome = gateway(true).ask(new WordTask(), FailureDrill.ALL_MODELS_OVERLOADED);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.FALLBACK);
        assertThat(outcome.notices()).hasSize(5).last().isEqualTo(WordTask.FALLBACK_NOTE);
        assertThat(model.prompts()).isEmpty();
    }

    @Test
    void withoutABackupModelTheRulesAnswerRightAfterTheMainModel() {
        model.fails(overloaded()).fails(overloaded());

        var outcome = gateway(false).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.FALLBACK);
        assertThat(model.prompts()).hasSize(2);
    }

    private LlmGateway gateway(boolean withBackup) {
        var properties = AgentPropertiesFixture.properties(true, true, withBackup ? BACKUP : "");
        return TestGateways.gateway(model, executor, properties, "test-key", clock, meters);
    }
}
