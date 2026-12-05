package com.nedkuj.pathwise.agent;

/** The LLM answered, but not with something we can use. The message goes back to the model on a retry. */
public class InvalidLlmOutputException extends RuntimeException {

    public InvalidLlmOutputException(String message) {
        super(message);
    }

    public InvalidLlmOutputException(String message, Throwable cause) {
        super(message, cause);
    }
}
