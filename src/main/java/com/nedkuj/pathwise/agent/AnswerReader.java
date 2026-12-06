package com.nedkuj.pathwise.agent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Component;

/**
 * Turns a model's response into a task's answer record, or says exactly why it can't. Keeps one
 * {@link BeanOutputConverter} per answer type, since building its JSON schema is not free.
 */
@Component
class AnswerReader {

    private final Map<Class<?>, BeanOutputConverter<?>> converters = new ConcurrentHashMap<>();

    /** The converter for {@code type}, whose format instructions go into the prompt. */
    @SuppressWarnings("unchecked") // the map only ever holds a converter under its own type
    <A> BeanOutputConverter<A> converterFor(Class<A> type) {
        return (BeanOutputConverter<A>) converters.computeIfAbsent(type, BeanOutputConverter::new);
    }

    /**
     * The answer in {@code response}.
     *
     * @param maxTokens the cap the call ran under, named when the answer was cut off
     * @throws ModelRefusedException if the model declined to answer
     * @throws InvalidLlmOutputException if the answer is missing, cut off, empty or not the JSON we asked for
     */
    <A> A read(ChatResponse response, BeanOutputConverter<A> converter, int maxTokens) {
        if (response.hasFinishReasonCategory(FinishReasonCategory.FILTERED)) {
            throw new ModelRefusedException("the model declined to answer");
        }
        if (response.hasFinishReasonCategory(FinishReasonCategory.TRUNCATED)) {
            throw new InvalidLlmOutputException("the answer hit the %d-token cap".formatted(maxTokens));
        }
        var text = response.getResult().getOutput().getText();
        if (text == null || text.isBlank()) {
            throw new InvalidLlmOutputException("the model returned an empty answer");
        }
        A answer;
        try {
            answer = converter.convert(text);
        } catch (RuntimeException e) {
            throw new InvalidLlmOutputException("the answer is not valid JSON for the schema", e);
        }
        if (answer == null) {
            throw new InvalidLlmOutputException("the answer is empty JSON");
        }
        return answer;
    }
}
