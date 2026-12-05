package com.nedkuj.pathwise.agent;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;

/** Builds an {@link LlmGateway} on a stubbed model, for unit tests of the agent's tasks. */
public final class TestGateways {

    private TestGateways() {
    }

    /** A gateway with an API key, drills on, and a fresh circuit breaker. */
    public static LlmGateway gateway(StubChatModel model, ExecutorService executor) {
        var properties = AgentPropertiesFixture.properties(true, true);
        var connection = new AnthropicConnectionProperties();
        connection.setApiKey("test-key");
        return new LlmGateway(ChatClient.builder(model), connection,
                new LlmCircuitBreaker(Clock.systemUTC(), properties), properties, executor, new SimpleMeterRegistry());
    }
}
