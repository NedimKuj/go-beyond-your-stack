package com.nedkuj.pathwise.agent.ask;

/** Where a catalog skill stands for one person and their goal, as the gap analysis works it out. */
public enum SkillStanding {
    /** Still to learn: the goal asks for it, the person added it, or a skill on the path needs it first. */
    ON_PATH(true),
    /** The goal asks for it and the person already has the level needed. */
    COVERED(true),
    /** The goal asks for it, but a head start from a skill the person knows makes the step unnecessary. */
    SKIPPED(true),
    /** The goal asked for it and the person took it off. */
    REMOVED(false),
    /** The person knows it, and the goal does not ask for it. */
    KNOWN(false),
    /** Neither the goal nor anything on the path needs it. */
    NOT_NEEDED(false);

    private final boolean neededByGoal;

    SkillStanding(boolean neededByGoal) {
        this.neededByGoal = neededByGoal;
    }

    /** Whether the goal, as the person has adjusted it, needs the skill. */
    public boolean neededByGoal() {
        return neededByGoal;
    }
}
