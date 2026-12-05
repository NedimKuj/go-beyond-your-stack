package com.nedkuj.pathwise.support;

import com.nedkuj.pathwise.goal.Goal;
import com.nedkuj.pathwise.profile.GoalAdjustments;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.profile.SkillLevel;
import java.util.List;
import java.util.UUID;

public final class Profiles {

    private Profiles() {
    }

    public static Profile profile(Goal goal, SkillLevel... skills) {
        return experiencedProfile(0, goal, skills);
    }

    public static Profile experiencedProfile(int yearsOfExperience, Goal goal, SkillLevel... skills) {
        return new Profile(
                UUID.randomUUID(), "Test", yearsOfExperience, List.of(skills), goal, GoalAdjustments.none(), 10);
    }
}
