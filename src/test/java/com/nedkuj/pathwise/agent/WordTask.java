package com.nedkuj.pathwise.agent;

/**
 * The smallest task there is, for testing the gateway on its own: name one word, never the word
 * {@code invented}. The model answers {@code {"word": "..."}}.
 */
public final class WordTask implements LlmTask<WordTask.WordAnswer, String> {

    public static final String GOOD = "{\"word\": \"record\"}";
    public static final String INVENTED = "{\"word\": \"invented\"}";
    public static final String FALLBACK_NOTE = "Used the word list instead.";

    public record WordAnswer(String word) {
    }

    @Override
    public String name() {
        return "word";
    }

    @Override
    public Class<WordAnswer> answerType() {
        return WordAnswer.class;
    }

    @Override
    public String instructions() {
        return "Name one Java keyword.";
    }

    @Override
    public String input() {
        return "<request>any</request>";
    }

    @Override
    public String check(WordAnswer answer) {
        if ("invented".equals(answer.word())) {
            throw new InvalidLlmOutputException("\"invented\" is not a real word");
        }
        return answer.word();
    }

    @Override
    public String inventedAnswer() {
        return INVENTED;
    }

    @Override
    public String fallbackNote() {
        return FALLBACK_NOTE;
    }
}
