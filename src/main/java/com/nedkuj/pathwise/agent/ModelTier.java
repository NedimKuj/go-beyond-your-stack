package com.nedkuj.pathwise.agent;

import org.springframework.ai.chat.client.ChatClient;

/**
 * One model {@link LlmGateway} can ask, in the order it asks them, with its own circuit breaker.
 *
 * @param keySet whether the provider's key is set, so the model can be asked at all
 */
record ModelTier(
        AnswerSource source, Provider provider, String model, ChatClient chat, boolean keySet,
        LlmCircuitBreaker breaker) {

    /** Whether this is the main model, the only one that thinks and takes an effort setting. */
    boolean isMain() {
        return source == AnswerSource.LLM;
    }
}
