package com.nedkuj.pathwise.agent;

/**
 * A simulated LLM failure, so a demo can show each failure path on purpose. A drill replaces the
 * provider call only: the timeout, retry, validation, circuit breaker and fallback all run as they
 * do for a real failure. Drills never reach the provider, so they also work without an API key.
 * They are refused unless {@code pathwise.agent.drills} is on.
 */
public enum FailureDrill {
    /** No drill: call the LLM for real. */
    NONE("No drill: call Claude"),
    /** The model hangs past the timeout. */
    TIMEOUT("Model too slow (timeout)"),
    /** The provider rejects the API key with 401. */
    BAD_KEY("API key rejected (401)"),
    /** The provider is overloaded (529) on every attempt. */
    OVERLOADED("Provider overloaded (529)"),
    /** The model answers in prose instead of JSON. */
    MALFORMED_ANSWER("Answer is not JSON"),
    /** The model answers JSON naming skills that are not in the graph. */
    INVENTED_SKILLS("Answer invents skills");

    private final String label;

    FailureDrill(String label) {
        this.label = label;
    }

    /** What the drill does, in words for a menu. */
    public String label() {
        return label;
    }
}
