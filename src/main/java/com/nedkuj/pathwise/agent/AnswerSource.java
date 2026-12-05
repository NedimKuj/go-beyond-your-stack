package com.nedkuj.pathwise.agent;

/** Who answered an agent question. */
public enum AnswerSource {
    /** The main LLM, with its answer checked by code before it was used. */
    LLM,
    /** The backup LLM, asked when the main one failed or answered badly; its answer is checked the same way. */
    BACKUP_LLM,
    /** Plain rules in code, used when the LLM is off, fails or gives an answer that can't be used. */
    FALLBACK
}
