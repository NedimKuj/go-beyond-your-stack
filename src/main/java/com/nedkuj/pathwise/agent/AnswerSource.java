package com.nedkuj.pathwise.agent;

/** Who answered an agent question. */
public enum AnswerSource {
    /** The main LLM, with its answer checked by code before it was used. */
    LLM,
    /** The backup LLM, asked when the main one failed or answered badly; its answer is checked the same way. */
    BACKUP_LLM,
    /**
     * Google's Gemini, asked last before the rules. It runs on another company's servers with its own
     * key, so it can still answer when Anthropic is down or refuses the key.
     */
    GEMINI,
    /** Plain rules in code, used when the LLM is off, fails or gives an answer that can't be used. */
    FALLBACK;

    /** Who answered, in a few words for a badge. */
    public String label() {
        return switch (this) {
            case LLM -> "Claude";
            case BACKUP_LLM -> "Claude backup";
            case GEMINI -> "Gemini backup";
            case FALLBACK -> "Built-in rules";
        };
    }

    /** Whether a backup model answered, after the main one could not. */
    public boolean isBackup() {
        return this == BACKUP_LLM || this == GEMINI;
    }
}
