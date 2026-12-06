package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

class AnswerReaderTest {

    record Word(String word) {
    }

    private final AnswerReader reader = new AnswerReader();

    @Test
    void readsJsonIntoTheAnswerRecord() {
        var answer = reader.read(response("{\"word\":\"kotlin\"}", "end_turn"), reader.converterFor(Word.class), 500);

        assertThat(answer).isEqualTo(new Word("kotlin"));
    }

    @Test
    void keepsOneConverterPerAnswerType() {
        assertThat(reader.converterFor(Word.class)).isSameAs(reader.converterFor(Word.class));
    }

    @Test
    void namesTheCapWhenTheAnswerWasCutOff() {
        assertThatThrownBy(() -> reader.read(response("{\"wo", "max_tokens"), reader.converterFor(Word.class), 700))
                .isInstanceOf(InvalidLlmOutputException.class)
                .hasMessage("the answer hit the 700-token cap");
    }

    @Test
    void aRefusalIsNotAnInvalidAnswer() {
        assertThatThrownBy(() -> reader.read(response("", "refusal"), reader.converterFor(Word.class), 500))
                .isInstanceOf(ModelRefusedException.class);
    }

    @Test
    void proseIsNotTheJsonAskedFor() {
        assertThatThrownBy(() -> reader.read(response("Sure! Kotlin.", "end_turn"), reader.converterFor(Word.class), 500))
                .isInstanceOf(InvalidLlmOutputException.class)
                .hasMessage("the answer is not valid JSON for the schema");
    }

    private static ChatResponse response(String text, String finishReason) {
        var metadata = ChatGenerationMetadata.builder().finishReason(finishReason).build();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text), metadata)));
    }
}
