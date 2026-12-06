package com.nedkuj.pathwise.agent.health;

import static com.nedkuj.pathwise.agent.ProviderErrors.overloaded;
import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.AgentPropertiesFixture;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.StubChatModel;
import com.nedkuj.pathwise.agent.TestGateways;
import com.nedkuj.pathwise.agent.WordTask;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Status;

class AiCoachHealthIndicatorTest {

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final Clock clock = Clock.systemUTC();
    private final AgentPropertiesFixture.Builder properties = AgentPropertiesFixture.builder().failureThreshold(1).dailyTokens(5_000);

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void isUpAndNotDegradedWhileEveryBreakerIsClosed() {
        var health = indicator().health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("degraded", false)
                .containsEntry("tokensToday", 0L)
                .containsEntry("dailyTokenCap", 5_000L);
    }

    @Test
    void staysUpButShowsDegradedWhenAModelIsPaused() {
        model.fails(overloaded()).fails(overloaded());
        var gateway = TestGateways.gateway(model, executor, properties.build(), "test-key", clock, meters);
        gateway.ask(new WordTask(), FailureDrill.NONE);

        var health = new AiCoachHealthIndicator(gateway, TestGateways.ledger(clock, meters, properties.build())).health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("degraded", true);
        assertThat(health.getDetails().get("models")).isInstanceOfSatisfying(Map.class, models ->
                assertThat(models.get(TestGateways.MAIN_MODEL)).isInstanceOfSatisfying(Map.class, main ->
                        assertThat(main).containsEntry("circuit", "OPEN").containsEntry("tier", "LLM")));
    }

    private AiCoachHealthIndicator indicator() {
        var gateway = TestGateways.gateway(model, executor, properties.build(), "test-key", clock, meters);
        return new AiCoachHealthIndicator(gateway, TestGateways.ledger(clock, meters, properties.build()));
    }
}
