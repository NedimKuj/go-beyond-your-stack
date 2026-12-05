package com.nedkuj.pathwise.agent;

/** Who answered an agent question. */
public enum AnswerSource {
    /** The LLM, with its answer checked by code before it was used. */
    LLM,
    /** Plain rules in code, used when the LLM is off, fails or gives an answer that can't be used. */
    FALLBACK
}
