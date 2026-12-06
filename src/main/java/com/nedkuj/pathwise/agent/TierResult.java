package com.nedkuj.pathwise.agent;

/**
 * What asking one model came to, after any retries: a usable answer, or why there is none and what
 * that says about the model's health.
 *
 * @param <R> the task's checked result
 */
sealed interface TierResult<R> {

    /** The model gave an answer that passed the task's checks. */
    record Usable<R>(R value) implements TierResult<R> {
    }

    /** The model gave no usable answer. */
    record Unusable<R>(FallbackReason reason, ModelSignal signal) implements TierResult<R> {
    }

    /** What a failed call says about the model's health, for its circuit breaker. */
    enum ModelSignal {
        /** The model answered, though not usefully. */
        UP,
        /** The model could not be reached or refused the key. */
        DOWN,
        /** The call never reached the model. */
        NONE
    }
}
