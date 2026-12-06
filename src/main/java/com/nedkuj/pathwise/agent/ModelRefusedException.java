package com.nedkuj.pathwise.agent;

/**
 * The model declined to answer, for example because a safety check stopped it. Asking the same model
 * again would get the same refusal, so the gateway moves on to the next model instead.
 */
class ModelRefusedException extends RuntimeException {

    ModelRefusedException(String message) {
        super(message);
    }
}
