package com.nedkuj.pathwise.agent;

/** Why keyword matching answered instead of the LLM, in words fit to show the person. */
public enum FallbackReason {
    SWITCHED_OFF("The AI coach is switched off, so keyword matching read your goal."),
    NO_API_KEY("No Anthropic API key is set, so keyword matching read your goal."),
    CIRCUIT_OPEN("Claude failed several times in a row, so it is paused for a moment and keyword matching read your goal."),
    TIMEOUT("Claude took too long to answer, so keyword matching read your goal instead."),
    REJECTED("Anthropic refused the call, for example because the API key is wrong, so keyword matching read your goal instead."),
    PROVIDER_ERROR("Claude could not be reached, so keyword matching read your goal instead."),
    INVALID_ANSWER("Claude's answer could not be used, so keyword matching read your goal instead.");

    private final String message;

    FallbackReason(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}
