package com.nedkuj.pathwise.agent.recovery;

/** How a recovery plan makes a goal skill cheaper. */
public enum RecoveryKind {
    /** Take the skill out of the goal. */
    DROP,
    /** Aim for a lower level of the skill. */
    LOWER
}
