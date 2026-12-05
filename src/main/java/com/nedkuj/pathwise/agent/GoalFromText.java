package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.profile.Profile;

/** A profile after its goal was replaced by one interpreted from free text. */
public record GoalFromText(GoalInterpretation interpretation, Profile profile) {
}
