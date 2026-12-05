package com.nedkuj.pathwise.goal;

import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.List;
import org.springframework.stereotype.Component;

/** Turns any kind of goal into the skills it requires, in the order the goal lists them. */
@Component
public class GoalResolver {

    private final RoleCatalog roles;
    private final SkillGraph graph;

    public GoalResolver(RoleCatalog roles, SkillGraph graph) {
        this.roles = roles;
        this.graph = graph;
    }

    /**
     * @throws UnknownRoleException if a role goal names a role we have no template for
     * @throws com.nedkuj.pathwise.skill.UnknownSkillException if the goal names a skill not in the graph
     */
    public List<Requirement> requirementsFor(Goal goal) {
        var requirements = switch (goal) {
            case RoleGoal(var roleId) -> roles.get(roleId).requirements();
            case StackGoal(var skillId, var level) -> List.of(new Requirement(skillId, level));
            case ProjectGoal project -> project.requirements();
        };
        requirements.forEach(requirement -> graph.requireKnown(requirement.skillId()));
        return requirements;
    }
}
