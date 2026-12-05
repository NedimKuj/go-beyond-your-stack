package com.nedkuj.pathwise.path;

public class StepNotFoundException extends RuntimeException {

    public StepNotFoundException(int skillId) {
        super("The path has no step for skill " + skillId);
    }
}
