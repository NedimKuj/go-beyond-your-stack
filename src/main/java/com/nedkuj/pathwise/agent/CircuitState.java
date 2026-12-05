package com.nedkuj.pathwise.agent;

/** Where a model's circuit breaker stands. */
public enum CircuitState {
    /** Calls go through. */
    CLOSED,
    /** Calls are skipped until the pause ends. */
    OPEN,
    /** The pause ended and one trial call is in flight; the others are still skipped. */
    HALF_OPEN
}
