package com.nedkuj.pathwise.agent;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatProperties;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;
import org.springframework.context.ApplicationEventPublisher;

/** Builds an {@link LlmGateway} on a stubbed model, for unit tests of the agent's tasks. */
public final class TestGateways {

    /** The main model's name in tests. */
    public static final String MAIN_MODEL = "claude-haiku-5-5";

    private TestGateways() {
    }

    /** A gateway with an API key, drills on, fresh circuit breakers and no backup model. */
    public static LlmGateway gateway(StubChatModel model, ExecutorService executor) {
        return gateway(model, executor, AgentPropertiesFixture.properties(true, true));
    }

    public static LlmGateway gateway(StubChatModel model, ExecutorService executor, AgentProperties properties) {
        return gateway(model, executor, properties, "test-key", Clock.systemUTC(), new SimpleMeterRegistry());
    }

    public static LlmGateway gateway(
            StubChatModel model,
            ExecutorService executor,
            AgentProperties properties,
            String apiKey,
            Clock clock,
            MeterRegistry meters) {
        return gateway(model, executor, properties, apiKey, clock, meters, event -> {
        });
    }

    public static LlmGateway gateway(
            StubChatModel model,
            ExecutorService executor,
            AgentProperties properties,
            String apiKey,
            Clock clock,
            MeterRegistry meters,
            ApplicationEventPublisher events) {
        var connection = new AnthropicConnectionProperties();
        connection.setApiKey(apiKey);
        var chat = new AnthropicChatProperties();
        chat.setModel(MAIN_MODEL);
        return new LlmGateway(ChatClient.builder(model), connection, chat, properties, clock, executor, meters, events);
    }
}
