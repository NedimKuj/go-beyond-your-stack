package com.nedkuj.pathwise.agent;

/** Who picked the skills for a free-text goal. */
public enum InterpretationSource {
    /** The LLM, with its answer checked against the skill graph. */
    LLM,
    /** Keyword matching on role templates and skill names, used when the LLM is off or fails. */
    FALLBACK
}
