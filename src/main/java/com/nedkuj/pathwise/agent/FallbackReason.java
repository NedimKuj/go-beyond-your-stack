package com.nedkuj.pathwise.agent;

/** Why the built-in rules answered instead of the LLM, in words fit to show the person, naming no model or provider. */
public enum FallbackReason {
    SWITCHED_OFF("The AI coach is switched off, so Pathwise's built-in rules answered."),
    NO_API_KEY("No AI provider key is set, so Pathwise's built-in rules answered."),
    CIRCUIT_OPEN("The AI coach failed several times in a row, so it is paused for a moment and Pathwise's built-in rules answered."),
    TIMEOUT("The AI coach took too long to answer, so Pathwise's built-in rules answered instead."),
    REJECTED("The AI provider refused the call, for example because the API key is wrong, so Pathwise's built-in rules answered instead."),
    PROVIDER_ERROR("The AI coach could not be reached, so Pathwise's built-in rules answered instead."),
    INVALID_ANSWER("The AI coach's answer could not be used, so Pathwise's built-in rules answered instead."),
    RATE_LIMITED("The AI provider asked us to slow down, so Pathwise's built-in rules answered instead."),
    REFUSED("The AI coach declined to answer this, so Pathwise's built-in rules answered instead."),
    BUSY("The AI coach is busy with other questions right now, so Pathwise's built-in rules answered instead."),
    BUDGET_SPENT("The AI coach has used up today's token budget, so Pathwise's built-in rules answer until midnight.");

    private final String message;

    FallbackReason(String message) {
        this.message = message;
    }

    /** A few words for a list, such as "Timed out". */
    public String label() {
        return switch (this) {
            case SWITCHED_OFF -> "Switched off";
            case NO_API_KEY -> "No API key";
            case CIRCUIT_OPEN -> "Breaker open";
            case TIMEOUT -> "Timed out";
            case REJECTED -> "Key rejected";
            case PROVIDER_ERROR -> "Provider error";
            case INVALID_ANSWER -> "Unusable answer";
            case RATE_LIMITED -> "Rate limited";
            case REFUSED -> "Refused";
            case BUSY -> "Too busy";
            case BUDGET_SPENT -> "Budget spent";
        };
    }

    /**
     * Whether a different model from the same provider could still answer. A switch, a missing key
     * or a rejected key holds for every model on the same account, so asking another one there is
     * pointless; a model from another provider, with its own key, may still answer.
     */
    public boolean anotherModelMayHelp() {
        return switch (this) {
            case SWITCHED_OFF, NO_API_KEY, REJECTED, BUSY, BUDGET_SPENT -> false;
            case CIRCUIT_OPEN, TIMEOUT, PROVIDER_ERROR, INVALID_ANSWER, RATE_LIMITED, REFUSED -> true;
        };
    }

    /**
     * Whether the reason holds for every model of every provider, so no other tier is worth asking:
     * the switch, the shared limit on calls at once, and the daily token budget belong to Pathwise,
     * not to one provider.
     */
    public boolean holdsForEveryModel() {
        return switch (this) {
            case SWITCHED_OFF, BUSY, BUDGET_SPENT -> true;
            case NO_API_KEY, REJECTED, CIRCUIT_OPEN, TIMEOUT, PROVIDER_ERROR, INVALID_ANSWER, RATE_LIMITED, REFUSED -> false;
        };
    }

    public String message() {
        return message;
    }
}
