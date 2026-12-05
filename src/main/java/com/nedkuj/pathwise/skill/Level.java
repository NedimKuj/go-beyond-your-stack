package com.nedkuj.pathwise.skill;

/**
 * How well someone knows a skill. Each level carries the cumulative effort, in multiples of a
 * skill's base hours, that it takes to reach it from {@link #NONE}.
 */
public enum Level {
    NONE(0),
    BEGINNER(1),
    INTERMEDIATE(3),
    ADVANCED(6),
    EXPERT(10);

    private final int effortUnits;

    Level(int effortUnits) {
        this.effortUnits = effortUnits;
    }

    public boolean isAtLeast(Level other) {
        return compareTo(other) >= 0;
    }

    /** Effort units needed to move from this level up to {@code target}; zero if already there. */
    public int effortUnitsTo(Level target) {
        return Math.max(0, target.effortUnits - effortUnits);
    }

    /** The level a prerequisite must reach before someone can work towards this level. */
    public Level prerequisiteLevel() {
        return switch (this) {
            case NONE -> NONE;
            case BEGINNER, INTERMEDIATE -> BEGINNER;
            case ADVANCED, EXPERT -> INTERMEDIATE;
        };
    }

    public static Level max(Level a, Level b) {
        return a.isAtLeast(b) ? a : b;
    }
}
