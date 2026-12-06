package com.nedkuj.pathwise.agent;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatProperties;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.context.ApplicationEventPublisher;

/** Builds an {@link LlmGateway} on a stubbed model, for unit tests of the agent's tasks. */
public final class TestGateways {

    /** The main model's name in tests. */
    public static final String MAIN_MODEL = "claude-haiku-5-5";

    /** The Gemini model's name in tests. */
    public static final String GEMINI_MODEL = "gemini-3.5-flash-lite";

    private TestGateways() {
    }

    /** A token ledger on {@code meters}, for tests outside this package. */
    public static TokenLedger ledger(Clock clock, MeterRegistry meters, AgentProperties properties) {
        return new TokenLedger(clock, meters, properties);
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
        return gateway(model, null, executor, properties, apiKey, clock, meters, events);
    }

    /** A gateway that also asks Gemini, played by its own stub, after the Claude models; events go nowhere. */
    public static LlmGateway gateway(
            StubChatModel model, StubChatModel gemini, ExecutorService executor, AgentProperties properties,
            String apiKey) {
        return gateway(model, gemini, executor, properties, apiKey, Clock.systemUTC(), new SimpleMeterRegistry(),
                event -> {
                });
    }

    /**
     * A gateway that also asks Gemini, played by its own stub, after the Claude models.
     *
     * @param gemini the stub in Gemini's place, or {@code null} to leave Gemini out
     */
    public static LlmGateway gateway(
            StubChatModel model,
            StubChatModel gemini,
            ExecutorService executor,
            AgentProperties properties,
            String apiKey,
            Clock clock,
            MeterRegistry meters,
            ApplicationEventPublisher events) {
        var geminiModels = new StaticListableBeanFactory();
        if (gemini != null) {
            geminiModels.addBean("geminiModel", new GeminiModel(ChatClient.create(gemini), GEMINI_MODEL));
        }
        var connection = new AnthropicConnectionProperties();
        connection.setApiKey(apiKey);
        var chat = new AnthropicChatProperties();
        chat.setModel(MAIN_MODEL);
        var metrics = new AgentMetrics(meters, clock, events);
        var ledger = new TokenLedger(clock, meters, properties);
        var tiers = new ModelTiers(ChatClient.builder(model), connection, chat, properties,
                geminiModels.getBeanProvider(GeminiModel.class), clock, metrics);
        var attempts = new ModelAttempts(properties, new ModelCaller(properties), new AnswerReader(), ledger,
                metrics, executor);
        return new LlmGateway(properties, tiers, attempts, ledger, metrics);
    }
}
