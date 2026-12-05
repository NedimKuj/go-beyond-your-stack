package com.nedkuj.pathwise.agent.recovery;

import java.util.List;

/** A recovery plan that no longer fits the path, for example because a step was done since. */
public class InvalidRecoveryException extends RuntimeException {

    private final List<String> problems;

    InvalidRecoveryException(List<String> problems) {
        super("That plan can't be applied: %s.".formatted(String.join("; ", problems)));
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
