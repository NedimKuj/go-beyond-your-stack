package com.nedkuj.pathwise.agent;

import static com.nedkuj.pathwise.agent.ProviderErrors.geminiUnauthorized;
import static com.nedkuj.pathwise.agent.ProviderErrors.geminiUnavailable;
import static com.nedkuj.pathwise.agent.ProviderErrors.overloaded;
import static com.nedkuj.pathwise.agent.ProviderErrors.unauthorized;
import static com.nedkuj.pathwise.agent.WordTask.GOOD;
import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatOptions;

/** Gemini as the last model tier: another company, with its own key, asked after both Claude models. */
class LlmGatewayGeminiTest {

    private static final String BACKUP = "claude-haiku-4-5";

    private final StubChatModel claude = new StubChatModel();
    private final StubChatModel gemini = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void geminiAnswersWhenBothClaudeModelsAreOverloaded() {
        claude.fails(overloaded()).fails(overloaded()).fails(overloaded()).fails(overloaded());
        gemini.answers(GOOD);

        var outcome = gateway("test-key").ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.Answered.class, answered -> {
            assertThat(answered.value()).isEqualTo("record");
            assertThat(answered.source()).isEqualTo(AnswerSource.GEMINI);
            assertThat(answered.model()).isEqualTo(TestGateways.GEMINI_MODEL);
            assertThat(answered.missedBecause()).isEqualTo(FallbackReason.PROVIDER_ERROR);
        });
        assertThat(outcome.provenance().byBackup()).isTrue();
        assertThat(outcome.notices()).hasSize(4);
    }

    @Test
    void aRejectedAnthropicKeySkipsTheClaudeBackupButNotGemini() {
        claude.fails(unauthorized());
        gemini.answers(GOOD);

        var outcome = gateway("test-key").ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.GEMINI);
        assertThat(outcome.provenance().fallbackReason()).isEqualTo(FallbackReason.REJECTED);
        assertThat(claude.prompts()).hasSize(1);
    }

    @Test
    void geminiAnswersWithoutAnAnthropicKey() {
        gemini.answers(GOOD);

        var outcome = gateway("").ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.GEMINI);
        assertThat(outcome.provenance().fallbackReason()).isEqualTo(FallbackReason.NO_API_KEY);
        assertThat(outcome.notices()).first().isEqualTo("No ANTHROPIC_API_KEY is set.");
        assertThat(claude.prompts()).isEmpty();
    }

    @Test
    void aRejectedGeminiKeyIsNotRetriedAndTheRulesAnswer() {
        claude.fails(unauthorized());
        gemini.fails(geminiUnauthorized());

        var outcome = gateway("test-key").ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.FALLBACK);
        assertThat(outcome.notices()).contains(
                "Backup model %s: LLM attempt 1 of 2 failed: the Gemini API answered 401 (UNAUTHENTICATED)."
                        .formatted(TestGateways.GEMINI_MODEL));
        assertThat(gemini.prompts()).hasSize(1);
    }

    @Test
    void anOverloadedGeminiGetsItsSecondAttempt() {
        claude.fails(unauthorized());
        gemini.fails(geminiUnavailable()).answers(GOOD);

        var outcome = gateway("test-key").ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.GEMINI);
        assertThat(gemini.prompts()).hasSize(2);
    }

    @Test
    void geminiGetsTheTokenCapButNoClaudeEffort() {
        claude.fails(unauthorized());
        gemini.answers(GOOD);

        gateway("test-key").ask(new WordTask(), FailureDrill.NONE);

        assertThat(gemini.prompts()).singleElement().satisfies(prompt -> {
            assertThat(prompt.getOptions().getModel()).isEqualTo(TestGateways.GEMINI_MODEL);
            assertThat(prompt.getOptions().getMaxTokens()).isEqualTo(300);
            assertThat(prompt.getOptions()).isInstanceOfSatisfying(AnthropicChatOptions.class,
                    options -> assertThat(options.getOutputConfig()).isNull());
        });
    }

    @Test
    void theClaudeDownDrillLeavesGeminiToAnswerForReal() {
        gemini.answers(GOOD);

        var outcome = gateway("test-key").ask(new WordTask(), FailureDrill.CLAUDE_DOWN);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.GEMINI);
        assertThat(claude.prompts()).isEmpty();
        assertThat(gemini.prompts()).hasSize(1);
    }

    @Test
    void theAllModelsDrillTakesDownGeminiToo() {
        var outcome = gateway("test-key").ask(new WordTask(), FailureDrill.ALL_MODELS_OVERLOADED);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.FALLBACK);
        assertThat(gemini.prompts()).isEmpty();
    }

    @Test
    void geminiIsListedAsTheLastModel() {
        assertThat(gateway("test-key").models()).extracting(ModelHealth::tier)
                .containsExactly(AnswerSource.LLM, AnswerSource.BACKUP_LLM, AnswerSource.GEMINI);
    }

    private LlmGateway gateway(String anthropicKey) {
        return TestGateways.gateway(claude, gemini, executor, AgentPropertiesFixture.properties(true, true, BACKUP),
                anthropicKey, new MutableClock(), new SimpleMeterRegistry(), event -> {
                });
    }
}
