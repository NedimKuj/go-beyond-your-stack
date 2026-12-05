package com.nedkuj.pathwise.agent;

import org.springframework.ai.chat.client.ChatClient;

/**
 * Google's Gemini, ready for {@link LlmGateway} to ask after the Claude models. A bean only when
 * {@code pathwise.agent.gemini.api-key} is set; it is not a {@code ChatModel} bean, so Claude stays
 * the one model Spring AI wires by default.
 *
 * @param chat a client on the Gemini chat model
 * @param model the Gemini model it asks, for logs, metrics and provenance
 */
record GeminiModel(ChatClient chat, String model) {
}
