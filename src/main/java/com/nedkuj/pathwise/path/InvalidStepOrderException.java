package com.nedkuj.pathwise.path;

import java.util.List;

/** An order for the remaining steps that leaves steps out, names unknown ones or breaks a prerequisite. */
public class InvalidStepOrderException extends RuntimeException {

    private final List<String> problems;

    InvalidStepOrderException(List<String> problems) {
        super("That order can't be used: %s.".formatted(String.join("; ", problems)));
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
