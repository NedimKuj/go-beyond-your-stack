package com.nedkuj.pathwise.agent;

/** Helpers for putting text a person typed into a prompt. */
public final class LlmText {

    private LlmText() {
    }

    /**
     * Makes typed text safe to put between data tags: angle brackets become look-alikes, so the text
     * cannot close the tag and pose as instructions, and control characters become spaces.
     */
    public static String asData(String text) {
        return text.replaceAll("[\\p{Cntrl}&&[^\\n]]", " ")
                .replace('<', '‹')
                .replace('>', '›');
    }

    /** Caps model-written text, so an answer cannot flood the page whatever the input asked for. */
    public static String shorten(String text, int max) {
        var stripped = text.strip();
        return stripped.length() <= max ? stripped : stripped.substring(0, max - 1) + "…";
    }

    /** Whether the model left a text field out or blank. */
    public static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
