package com.nedkuj.pathwise.agent;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.google.genai.common.GoogleGenAiThinkingLevel;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.util.StringUtils;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AgentProperties.class)
@EnableResilientMethods
class AgentConfiguration {

    /** Runs LLM calls off the request thread, so a slow provider can be cut off at the timeout. */
    @Bean(destroyMethod = "close")
    ExecutorService agentExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * Gemini, built here rather than by its Spring AI starter, so it exists only when a key is set and
     * never competes with Claude for the default chat model.
     */
    @Bean
    @Conditional(GeminiKeySet.class)
    GeminiModel geminiModel(AgentProperties properties) {
        var gemini = properties.gemini();
        var chatModel = GoogleGenAiChatModel.builder()
                // The client stops waiting when the gateway does, so a call it gave up on is not left running.
                .genAiClient(Client.builder()
                        .apiKey(gemini.apiKey())
                        .httpOptions(HttpOptions.builder().timeout(Math.toIntExact(properties.timeout().toMillis())).build())
                        .build())
                .options(GoogleGenAiChatOptions.builder()
                        .model(gemini.model())
                        .thinkingLevel(thinkingLevel(properties.effort()))
                        .build())
                // The gateway does its own timeout and retry, so the model must not stack its own on top.
                .retryTemplate(new RetryTemplate(RetryPolicy.withMaxRetries(0)))
                .build();
        return new GeminiModel(ChatClient.create(chatModel), gemini.model());
    }

    private static GoogleGenAiThinkingLevel thinkingLevel(AgentProperties.Effort effort) {
        return switch (effort) {
            case LOW -> GoogleGenAiThinkingLevel.LOW;
            case MEDIUM -> GoogleGenAiThinkingLevel.MEDIUM;
            case HIGH -> GoogleGenAiThinkingLevel.HIGH;
        };
    }

    /** Matches when {@code pathwise.agent.gemini.api-key} holds a key, not just when the property is there. */
    static final class GeminiKeySet implements Condition {

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return StringUtils.hasText(context.getEnvironment().getProperty("pathwise.agent.gemini.api-key"));
        }
    }
}
