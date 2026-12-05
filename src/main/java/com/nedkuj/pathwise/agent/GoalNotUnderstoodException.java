package com.nedkuj.pathwise.agent;

import java.util.List;

/** Neither the LLM nor the fallback found any skill in a free-text goal. */
public class GoalNotUnderstoodException extends RuntimeException {

    private final List<String> notices;

    GoalNotUnderstoodException(String text, List<String> notices) {
        super("Could not find any known skills in '%s'. Name a role, a technology or a stack.".formatted(text));
        this.notices = List.copyOf(notices);
    }

    public List<String> notices() {
        return notices;
    }
}
