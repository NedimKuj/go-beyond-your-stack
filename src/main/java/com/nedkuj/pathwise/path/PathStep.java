package com.nedkuj.pathwise.path;

import com.nedkuj.pathwise.gap.GapItem;
import com.nedkuj.pathwise.gap.GapReason;
import com.nedkuj.pathwise.gap.HeadStart;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.time.Instant;
import java.util.List;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;

/**
 * One step of a learning path: take a skill from one level to the next target.
 *
 * @param completedAt when the step was marked done, or {@code null} while it is to do
 * @param headStart what the person already knew that made this step shorter, or {@code null}
 */
@Table("path_step")
public record PathStep(
        @Embedded.Empty(prefix = "skill_") SkillRef skill,
        Level fromLevel,
        Level targetLevel,
        GapReason reason,
        int estimatedHours,
        @MappedCollection(idColumn = "plan_id", keyColumn = "prerequisite_position") List<Prerequisite> prerequisites,
        StepStatus status,
        Instant completedAt,
        HeadStart headStart) {

    public PathStep {
        prerequisites = List.copyOf(prerequisites);
    }

    static PathStep from(GapItem item) {
        return new PathStep(
                item.skill(), item.currentLevel(), item.targetLevel(), item.reason(), item.estimatedHours(),
                item.prerequisites().stream().map(Prerequisite::of).toList(), StepStatus.TODO, null, item.headStart());
    }

    public boolean isDone() {
        return status == StepStatus.DONE;
    }

    PathStep markDone(Instant at) {
        return new PathStep(skill, fromLevel, targetLevel, reason, estimatedHours, prerequisites, StepStatus.DONE, at,
                headStart);
    }
}
