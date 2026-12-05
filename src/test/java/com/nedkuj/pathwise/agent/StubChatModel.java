package com.nedkuj.pathwise.agent;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

/** A chat model that plays back scripted answers and failures, and records every prompt it gets. */
public final class StubChatModel implements ChatModel {

    private final Deque<Supplier<ChatResponse>> script = new ArrayDeque<>();
    private final List<Prompt> prompts = new ArrayList<>();

    public StubChatModel answers(String json) {
        script.add(() -> response(json, "end_turn"));
        return this;
    }

    public StubChatModel answersTruncated(String partialJson) {
        script.add(() -> response(partialJson, "max_tokens"));
        return this;
    }

    public StubChatModel fails(RuntimeException error) {
        script.add(() -> {
            throw error;
        });
        return this;
    }

    public StubChatModel hangsFor(Duration delay) {
        script.add(() -> {
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return response("{\"summary\": \"too late\", \"skills\": []}", "end_turn");
        });
        return this;
    }

    public List<Prompt> prompts() {
        return prompts;
    }

    @Override
    public synchronized ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        if (script.isEmpty()) {
            throw new IllegalStateException("No scripted answer left");
        }
        return script.poll().get();
    }

    private static ChatResponse response(String text, String finishReason) {
        var metadata = ChatGenerationMetadata.builder().finishReason(finishReason).build();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text), metadata)));
    }
}
