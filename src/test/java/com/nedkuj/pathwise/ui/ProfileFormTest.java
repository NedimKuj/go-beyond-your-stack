package com.nedkuj.pathwise.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.goal.ProjectGoal;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.profile.GoalAdjustments;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.profile.SkillLevel;
import com.nedkuj.pathwise.skill.Level;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProfileFormTest {

    @Test
    void projectGoalSurvivesARoundTripThroughTheForm() {
        var goal = new ProjectGoal("Booking API", List.of(new Requirement(80, Level.INTERMEDIATE)));
        var profile = new Profile(
                null, "Lea", 3, List.of(new SkillLevel(56, Level.BEGINNER, 1)), goal, GoalAdjustments.none(), 6);

        var form = ProfileForm.of(profile);

        assertThat(form.goalKind()).isEqualTo(GoalKind.PROJECT);
        assertThat(form.isGoalComplete()).isTrue();
        var request = form.toRequest();
        assertThat(request.goal()).isEqualTo(goal);
        assertThat(request.skills()).containsExactly(new SkillLevel(56, Level.BEGINNER, 1));
        assertThat(request.hoursPerWeek()).isEqualTo(6);
    }

    @Test
    void roleGoalWithoutARoleIsIncomplete() {
        var form = ProfileForm.blank(8);

        assertThat(form.goalKind()).isEqualTo(GoalKind.ROLE);
        assertThat(form.isGoalComplete()).isFalse();
    }
}
