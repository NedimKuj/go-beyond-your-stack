package com.nedkuj.pathwise.agent;

/** A company whose models share one key, so a refused or missing key holds for all of them. */
enum Provider {
    ANTHROPIC("Claude", "ANTHROPIC_API_KEY"),
    GOOGLE("Gemini", "GEMINI_API_KEY");

    private final String displayName;
    private final String keyVariable;

    Provider(String displayName, String keyVariable) {
        this.displayName = displayName;
        this.keyVariable = keyVariable;
    }

    String displayName() {
        return displayName;
    }

    /** The environment variable that holds this provider's key. */
    String keyVariable() {
        return keyVariable;
    }
}
