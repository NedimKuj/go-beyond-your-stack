package com.nedkuj.pathwise.agent.ask;

/** How much a skill the person asked about matters for their goal. */
public enum Relevance {
    /** The goal needs it: it is on the path, covered, or skipped thanks to a head start. */
    NEEDED("Needed for your goal"),
    /** The goal does not need it, but it would help. */
    USEFUL("Useful, not required"),
    /** It does not help with this goal. */
    NOT_NEEDED("Not needed for your goal"),
    /** The question is not about one skill, or the coach could not judge it. */
    OPEN("");

    private final String label;

    Relevance(String label) {
        this.label = label;
    }

    /** The verdict in words for a chip; empty for {@link #OPEN}. */
    public String label() {
        return label;
    }
}
