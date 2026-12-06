package com.nedkuj.pathwise.agent;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

/** A chat model in Claude's place that plays back scripted answers and failures, and records every prompt it gets. */
public final class StubChatModel implements ChatModel {

    private final Deque<Supplier<ChatResponse>> script = new ArrayDeque<>();
    private final List<Prompt> prompts = new ArrayList<>();

    public StubChatModel answers(String json) {
        script.add(() -> response(json, "end_turn"));
        return this;
    }

    /** Answers, and reports the tokens the call spent the way the provider does. */
    public StubChatModel answers(String json, int inputTokens, int outputTokens) {
        script.add(() -> {
            var metadata = ChatGenerationMetadata.builder().finishReason("end_turn").build();
            return new ChatResponse(List.of(new Generation(new AssistantMessage(json), metadata)),
                    ChatResponseMetadata.builder().usage(new DefaultUsage(inputTokens, outputTokens)).build());
        });
        return this;
    }

    /** Returns a response with no answer in it at all. */
    public StubChatModel answersNothing() {
        script.add(() -> new ChatResponse(List.of()));
        return this;
    }

    /** Declines to answer, as a model does when a safety check stops it. */
    public StubChatModel refuses() {
        script.add(() -> response("", "refusal"));
        return this;
    }

    /** Says it has started, then answers once {@code release} opens. */
    public StubChatModel answersAfter(CountDownLatch started, CountDownLatch release, String json) {
        script.add(() -> {
            started.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return response(json, "end_turn");
        });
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

    /** Anthropic's own options, as the real model has, so the ones only Claude takes survive the merge. */
    @Override
    public ChatOptions getOptions() {
        return AnthropicChatOptions.builder().build();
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
