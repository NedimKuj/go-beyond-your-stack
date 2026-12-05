package com.nedkuj.pathwise.agent;

/** A failure drill was asked for while {@code pathwise.agent.drills} is off. */
public class DrillsDisabledException extends RuntimeException {

    DrillsDisabledException(FailureDrill drill) {
        super("Failure drill %s is not available: start the app with pathwise.agent.drills=true (the demo profile)."
                .formatted(drill));
    }
}
