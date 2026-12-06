package com.nedkuj.pathwise.agent;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatProperties;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * The models the gateway asks, in order: the main Claude model, the backup Claude model when one is
 * set, then Gemini when its key is set. Each has its own circuit breaker.
 */
@Component
class ModelTiers {

    private final List<ModelTier> tiers;

    ModelTiers(
            ChatClient.Builder chatClientBuilder,
            AnthropicConnectionProperties connection,
            AnthropicChatProperties chatProperties,
            AgentProperties properties,
            ObjectProvider<GeminiModel> gemini,
            Clock clock,
            AgentMetrics metrics) {
        var claude = chatClientBuilder.build();
        boolean anthropicKeySet = StringUtils.hasText(connection.getApiKey());
        var tiers = new ArrayList<ModelTier>();
        tiers.add(new ModelTier(AnswerSource.LLM, Provider.ANTHROPIC, chatProperties.getModel(), claude,
                anthropicKeySet, new LlmCircuitBreaker(clock, properties)));
        if (properties.hasBackupModel()) {
            tiers.add(new ModelTier(AnswerSource.BACKUP_LLM, Provider.ANTHROPIC, properties.backupModel().strip(),
                    claude, anthropicKeySet, new LlmCircuitBreaker(clock, properties)));
        }
        gemini.ifAvailable(model -> tiers.add(new ModelTier(AnswerSource.GEMINI, Provider.GOOGLE, model.model(),
                model.chat(), true, new LlmCircuitBreaker(clock, properties))));
        tiers.forEach(metrics::watchBreaker);
        this.tiers = List.copyOf(tiers);
    }

    /** Every tier, main model first. */
    List<ModelTier> inOrder() {
        return tiers;
    }

    /** The tier that answers as {@code source}; empty when that tier is not set up. */
    Optional<ModelTier> find(AnswerSource source) {
        return tiers.stream().filter(tier -> tier.source() == source).findFirst();
    }
}
