package com.nedkuj.pathwise.goal;

import static com.nedkuj.pathwise.support.TestCatalog.GOALS;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.JSON;
import static com.nedkuj.pathwise.support.TestCatalog.ROLES;
import static com.nedkuj.pathwise.support.TestCatalog.SPRING_BOOT;
import static com.nedkuj.pathwise.support.TestCatalog.SQL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.UnknownSkillException;
import java.util.List;
import org.junit.jupiter.api.Test;

class GoalResolverTest {

    @Test
    void roleGoalUsesTheRoleTemplate() {
        var requirements = GOALS.requirementsFor(new RoleGoal("java-backend"));

        assertThat(requirements)
                .startsWith(new Requirement(JAVA, Level.ADVANCED), new Requirement(SPRING_BOOT, Level.ADVANCED))
                .containsAll(ROLES.get("java-backend").requirements());
    }

    @Test
    void stackGoalRequiresItsMainSkill() {
        assertThat(GOALS.requirementsFor(new StackGoal(SPRING_BOOT, Level.INTERMEDIATE)))
                .containsExactly(new Requirement(SPRING_BOOT, Level.INTERMEDIATE));
    }

    @Test
    void projectGoalListsItsOwnSkills() {
        var goal = new ProjectGoal("Expense tracker", List.of(new Requirement(SQL, Level.BEGINNER)));

        assertThat(GOALS.requirementsFor(goal)).containsExactly(new Requirement(SQL, Level.BEGINNER));
    }

    @Test
    void unknownRoleAndSkillAreRejected() {
        assertThatThrownBy(() -> GOALS.requirementsFor(new RoleGoal("astronaut")))
                .isInstanceOf(UnknownRoleException.class);
        assertThatThrownBy(() -> GOALS.requirementsFor(new StackGoal(424242, Level.BEGINNER)))
                .isInstanceOf(UnknownSkillException.class);
    }

    @Test
    void goalsReadFromJsonByType() {
        Goal goal = JSON.readValue("""
                {"type": "STACK", "skillId": 80, "level": "INTERMEDIATE"}
                """, Goal.class);

        assertThat(goal).isEqualTo(new StackGoal(SPRING_BOOT, Level.INTERMEDIATE));
    }

    @Test
    void everyRoleTemplateLoads() {
        assertThat(ROLES.all())
                .extracting(RoleTemplate::id)
                .contains("java-backend", "dotnet-backend", "frontend-react", "ai-engineer");
    }
}
