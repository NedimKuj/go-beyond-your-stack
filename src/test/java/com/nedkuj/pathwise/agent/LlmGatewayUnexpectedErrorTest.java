package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * An error the gateway does not expect, here an executor that refuses work, must still end in the
 * fallback and still count against the circuit breaker, so a half-open breaker is never left waiting.
 */
class LlmGatewayUnexpectedErrorTest {

    private final MutableClock clock = new MutableClock();
    private LlmGateway gateway;
    private LlmCircuitBreaker breaker;

    @BeforeEach
    void gatewayOnAClosedExecutor() {
        ExecutorService closed = Executors.newVirtualThreadPerTaskExecutor();
        closed.close();
        gateway = TestGateways.gateway(new StubChatModel(), closed, AgentPropertiesFixture.properties(true, false),
                "test-key", clock, new SimpleMeterRegistry());
        breaker = gateway.breakerFor(AnswerSource.LLM).orElseThrow();
    }

    @Test
    void fallsBackInsteadOfThrowing() {
        var outcome = gateway.ask(new EchoTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.FellBack.class,
                fellBack -> assertThat(fellBack.reason()).isEqualTo(FallbackReason.PROVIDER_ERROR));
        assertThat(outcome.notices()).anyMatch(notice -> notice.contains("failed unexpectedly"));
    }

    @Test
    void countsAsAFailureSoTheBreakerOpensAndReopensAfterAFailedTrial() {
        for (int call = 0; call < 3; call++) {
            gateway.ask(new EchoTask(), FailureDrill.NONE);
        }
        assertThat(breaker.state()).isEqualTo(LlmCircuitBreaker.State.OPEN);

        clock.advance(Duration.ofSeconds(61));
        gateway.ask(new EchoTask(), FailureDrill.NONE);

        assertThat(breaker.state()).isEqualTo(LlmCircuitBreaker.State.OPEN);
    }

    record EchoAnswer(String text) {
    }

    private static final class EchoTask implements LlmTask<EchoAnswer, String> {

        @Override
        public String name() {
            return "echo";
        }

        @Override
        public Class<EchoAnswer> answerType() {
            return EchoAnswer.class;
        }

        @Override
        public String instructions() {
            return "Echo the text.";
        }

        @Override
        public String input() {
            return "<text>hello</text>";
        }

        @Override
        public String check(EchoAnswer answer) {
            return answer.text();
        }

        @Override
        public String inventedAnswer() {
            return "{\"text\":\"invented\"}";
        }

        @Override
        public String fallbackNote() {
            return "Echoed by code instead.";
        }
    }
}
