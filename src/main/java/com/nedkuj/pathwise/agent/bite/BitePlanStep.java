package com.nedkuj.pathwise.agent.bite;

/** One timed part of today's session, such as "8 min: read the section on records". */
public record BitePlanStep(int minutes, String action) {
}
