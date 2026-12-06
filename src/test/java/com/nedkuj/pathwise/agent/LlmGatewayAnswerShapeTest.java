package com.nedkuj.pathwise.agent;

import static com.nedkuj.pathwise.agent.WordTask.GOOD;
import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.models.messages.OutputConfig;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.ai.anthropic.AnthropicChatOptions;

/** Answers the gateway cannot use however they are read: nothing, blank text, empty JSON. Each gets one more try. */
class LlmGatewayAnswerShapeTest {

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void aResponseWithNoAnswerIsRetried() {
        model.answersNothing().answers(GOOD);

        var outcome = TestGateways.gateway(model, executor).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().byLlm()).isTrue();
        assertThat(outcome.notices()).containsExactly("LLM attempt 1 of 2 failed: the model returned no answer.");
    }

    @Test
    void aBlankAnswerIsRetried() {
        model.answers("   ").answers(GOOD);

        var outcome = TestGateways.gateway(model, executor).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.notices()).containsExactly("LLM attempt 1 of 2 failed: the model returned an empty answer.");
    }

    @Test
    void jsonNullIsRetriedWithTheReason() {
        model.answers("null").answers(GOOD);

        var outcome = TestGateways.gateway(model, executor).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.notices()).containsExactly("LLM attempt 1 of 2 failed: the answer is empty JSON.");
        assertThat(model.prompts().getLast().getUserMessage().getText())
                .contains("Your previous answer was rejected: the answer is empty JSON.");
    }

    @Test
    void twoUnusableAnswersFallBackWithoutTrippingTheBreaker() {
        model.answers("prose, not JSON").answersNothing();
        var gateway = TestGateways.gateway(model, executor);

        var outcome = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.FellBack.class,
                fellBack -> assertThat(fellBack.reason()).isEqualTo(FallbackReason.INVALID_ANSWER));
        assertThat(gateway.breakerFor(AnswerSource.LLM)).hasValueSatisfying(
                breaker -> assertThat(breaker.consecutiveFailures()).isZero());
    }

    @ParameterizedTest
    @EnumSource(AgentProperties.Effort.class)
    void tellsTheMainModelHowHardToThink(AgentProperties.Effort effort) {
        var properties = AgentPropertiesFixture.builder().effort(effort).build();
        var tier = new ModelTier(AnswerSource.LLM, Provider.ANTHROPIC, "claude-haiku-5-5", null, true, null);

        var options = new ModelCaller(properties).optionsFor(tier, 500).build();

        assertThat(options).isInstanceOfSatisfying(AnthropicChatOptions.class, anthropic -> {
            assertThat(anthropic.getMaxTokens()).isEqualTo(500);
            assertThat(anthropic.getOutputConfig().effort())
                    .contains(OutputConfig.Effort.of(effort.name().toLowerCase(Locale.ROOT)));
        });
    }
}
