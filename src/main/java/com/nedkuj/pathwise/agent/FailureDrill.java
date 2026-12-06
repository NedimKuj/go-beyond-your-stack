package com.nedkuj.pathwise.agent;

/**
 * A simulated LLM failure, so a demo can show each failure path on purpose. A drill replaces the
 * provider call only: the timeout, retry, validation, circuit breaker and fallback all run as they
 * do for a real failure. Drills never reach the provider, so they also work without an API key.
 * They are refused unless {@code pathwise.agent.drills} is on.
 */
public enum FailureDrill {
    /** No drill: call the LLM for real. */
    NONE("No drill: ask the AI coach"),
    /** The model hangs past the timeout. */
    TIMEOUT("Model too slow (timeout)"),
    /** The provider rejects the API key with 401. */
    BAD_KEY("API key rejected (401)"),
    /** The main model rate-limits us (429) and asks us to wait a second before the next call. */
    RATE_LIMITED("Main model rate-limited (429)"),
    /** The main model is overloaded (529) on every attempt; a backup model, if set, is asked for real. */
    OVERLOADED("Main model overloaded (529)"),
    /** Both Claude models are overloaded (529), so Gemini, if its key is set, is asked for real. */
    CLAUDE_DOWN("Main provider overloaded (529)"),
    /** Every model, the backups included, is overloaded (529), so the built-in rules answer. */
    ALL_MODELS_OVERLOADED("Every model overloaded (529)"),
    /** The model answers in prose instead of JSON. */
    MALFORMED_ANSWER("Answer is not JSON"),
    /** The model answers JSON naming skills that are not in the graph. */
    INVENTED_SKILLS("Answer invents skills");

    private final String label;

    FailureDrill(String label) {
        this.label = label;
    }

    /**
     * The drill to play on one model. Drills hit the main model only, so the backup can show that it
     * takes over, except {@link #CLAUDE_DOWN}, which hits both Claude models, and
     * {@link #ALL_MODELS_OVERLOADED}, which hits every model.
     */
    FailureDrill on(AnswerSource model) {
        return switch (this) {
            case ALL_MODELS_OVERLOADED -> OVERLOADED;
            case CLAUDE_DOWN -> model == AnswerSource.GEMINI ? NONE : OVERLOADED;
            case NONE, TIMEOUT, BAD_KEY, RATE_LIMITED, OVERLOADED, MALFORMED_ANSWER, INVENTED_SKILLS ->
                    model == AnswerSource.LLM ? this : NONE;
        };
    }

    /** What the drill does, in words for a menu. */
    public String label() {
        return label;
    }
}
