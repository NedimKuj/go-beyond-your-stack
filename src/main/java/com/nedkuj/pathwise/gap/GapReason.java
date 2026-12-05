package com.nedkuj.pathwise.gap;

/** Why a skill is part of the gap. */
public enum GapReason {
    /** The goal asks for it. */
    GOAL,
    /** The person added it to the goal by hand. */
    ADDED,
    /** Another skill in the gap needs it first. */
    PREREQUISITE
}
