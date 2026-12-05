package com.nedkuj.pathwise.agent;

/** The LLM answered, but not with something we can use. */
class InvalidLlmOutputException extends RuntimeException {

    InvalidLlmOutputException(String message) {
        super(message);
    }

    InvalidLlmOutputException(String message, Throwable cause) {
        super(message, cause);
    }
}
