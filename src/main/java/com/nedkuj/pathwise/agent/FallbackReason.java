package com.nedkuj.pathwise.agent;

/** Why the built-in rules answered instead of the LLM, in words fit to show the person. */
public enum FallbackReason {
    SWITCHED_OFF("The AI coach is switched off, so Pathwise's built-in rules answered."),
    NO_API_KEY("No Anthropic API key is set, so Pathwise's built-in rules answered."),
    CIRCUIT_OPEN("Claude failed several times in a row, so it is paused for a moment and Pathwise's built-in rules answered."),
    TIMEOUT("Claude took too long to answer, so Pathwise's built-in rules answered instead."),
    REJECTED("Anthropic refused the call, for example because the API key is wrong, so Pathwise's built-in rules answered instead."),
    PROVIDER_ERROR("Claude could not be reached, so Pathwise's built-in rules answered instead."),
    INVALID_ANSWER("Claude's answer could not be used, so Pathwise's built-in rules answered instead.");

    private final String message;

    FallbackReason(String message) {
        this.message = message;
    }

    /**
     * Whether a different model could still answer. A switch, a missing key or a rejected key holds
     * for every model on the same account, so asking another one is pointless.
     */
    public boolean anotherModelMayHelp() {
        return switch (this) {
            case SWITCHED_OFF, NO_API_KEY, REJECTED -> false;
            case CIRCUIT_OPEN, TIMEOUT, PROVIDER_ERROR, INVALID_ANSWER -> true;
        };
    }

    public String message() {
        return message;
    }
}
