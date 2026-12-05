package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.goal.Goal;
import com.nedkuj.pathwise.goal.ProjectGoal;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.goal.StackGoal;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.profile.ProfileRequest;
import com.nedkuj.pathwise.profile.SkillLevel;
import com.nedkuj.pathwise.skill.Level;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.stream.IntStream;

/**
 * What the profile form posts. HTML forms send repeated rows as parallel lists, so skills arrive as
 * {@code skillIds}, {@code skillLevels} and {@code skillYears}, which {@link #toRequest()} zips back
 * into the API's {@link ProfileRequest}.
 */
record ProfileForm(
        @NotBlank @Size(max = 80) String name,
        @NotNull @PositiveOrZero @Max(60) Integer yearsOfExperience,
        @NotNull @Min(1) @Max(80) Integer hoursPerWeek,
        List<Integer> skillIds,
        List<Level> skillLevels,
        List<Integer> skillYears,
        @NotNull GoalKind goalKind,
        String roleId,
        Integer stackSkillId,
        Level stackLevel,
        @Size(max = 500) String projectDescription,
        List<Integer> projectSkillIds,
        List<Level> projectLevels) {

    ProfileForm {
        skillIds = orEmpty(skillIds);
        skillLevels = orEmpty(skillLevels);
        skillYears = orEmpty(skillYears);
        projectSkillIds = orEmpty(projectSkillIds);
        projectLevels = orEmpty(projectLevels);
    }

    static ProfileForm blank(int hoursPerWeek) {
        return new ProfileForm(
                "", 0, hoursPerWeek, List.of(), List.of(), List.of(), GoalKind.ROLE, null, null, Level.INTERMEDIATE,
                null, List.of(), List.of());
    }

    static ProfileForm of(Profile profile) {
        var skills = profile.skills();
        var form = new ProfileForm(
                profile.name(), profile.yearsOfExperience(), profile.hoursPerWeek(),
                skills.stream().map(SkillLevel::skillId).toList(),
                skills.stream().map(SkillLevel::level).toList(),
                skills.stream().map(SkillLevel::years).toList(),
                GoalKind.ROLE, null, null, Level.INTERMEDIATE, null, List.of(), List.of());
        return form.withGoal(profile.goal());
    }

    private ProfileForm withGoal(Goal goal) {
        return switch (goal) {
            case RoleGoal(var role) -> new ProfileForm(
                    name, yearsOfExperience, hoursPerWeek, skillIds, skillLevels, skillYears,
                    GoalKind.ROLE, role, null, stackLevel, null, List.of(), List.of());
            case StackGoal(var skillId, var level) -> new ProfileForm(
                    name, yearsOfExperience, hoursPerWeek, skillIds, skillLevels, skillYears,
                    GoalKind.STACK, null, skillId, level, null, List.of(), List.of());
            case ProjectGoal(var description, var requirements) -> new ProfileForm(
                    name, yearsOfExperience, hoursPerWeek, skillIds, skillLevels, skillYears,
                    GoalKind.PROJECT, null, null, stackLevel, description,
                    requirements.stream().map(Requirement::skillId).toList(),
                    requirements.stream().map(Requirement::level).toList());
        };
    }

    /** The rows of skills the person has, as the form shows them. */
    List<SkillLevel> skills() {
        return IntStream.range(0, skillIds.size())
                .mapToObj(i -> new SkillLevel(skillIds.get(i), skillLevels.get(i), skillYears.get(i)))
                .toList();
    }

    /** The rows of skills a project goal needs. */
    List<Requirement> projectRequirements() {
        return IntStream.range(0, projectSkillIds.size())
                .mapToObj(i -> new Requirement(projectSkillIds.get(i), projectLevels.get(i)))
                .toList();
    }

    ProfileRequest toRequest() {
        Goal goal = switch (goalKind) {
            case ROLE -> new RoleGoal(roleId);
            case STACK -> new StackGoal(stackSkillId, stackLevel);
            case PROJECT -> new ProjectGoal(projectDescription.strip(), projectRequirements());
        };
        return new ProfileRequest(name, yearsOfExperience, skills(), goal, hoursPerWeek);
    }

    @AssertTrue(message = "Each skill row needs a skill, a level and years")
    public boolean isSkillRowsComplete() {
        return skillLevels.size() == skillIds.size() && skillYears.size() == skillIds.size();
    }

    @AssertTrue(message = "Finish describing your goal")
    public boolean isGoalComplete() {
        if (goalKind == null) {
            return true;
        }
        return switch (goalKind) {
            case ROLE -> roleId != null && !roleId.isBlank();
            case STACK -> stackSkillId != null && stackLevel != null;
            case PROJECT -> projectDescription != null && !projectDescription.isBlank()
                    && !projectSkillIds.isEmpty()
                    && projectLevels.size() == projectSkillIds.size();
        };
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }
}
