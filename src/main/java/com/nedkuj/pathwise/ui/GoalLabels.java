package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.goal.Goal;
import com.nedkuj.pathwise.goal.ProjectGoal;
import com.nedkuj.pathwise.goal.RoleCatalog;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.goal.RoleTemplate;
import com.nedkuj.pathwise.goal.StackGoal;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Short human titles for goals, for headers and cards. */
@Component
class GoalLabels {

    private final RoleCatalog roles;
    private final SkillGraph graph;

    GoalLabels(RoleCatalog roles, SkillGraph graph) {
        this.roles = roles;
        this.graph = graph;
    }

    String describe(Goal goal) {
        return switch (goal) {
            case RoleGoal(var roleId) -> roles.find(roleId).map(RoleTemplate::name).orElse(roleId);
            case StackGoal(var skillId, var level) ->
                    "%s at %s level".formatted(graph.get(skillId).name(), level.name().toLowerCase(Locale.ROOT));
            case ProjectGoal project -> project.description();
        };
    }

    String kind(Goal goal) {
        return switch (goal) {
            case RoleGoal role -> "Role";
            case StackGoal stack -> "New stack";
            case ProjectGoal project -> "Project";
        };
    }
}
