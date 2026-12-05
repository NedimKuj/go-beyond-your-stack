package com.nedkuj.pathwise.path;

import com.nedkuj.pathwise.gap.GapItem;
import com.nedkuj.pathwise.gap.GapReason;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.time.Instant;
import java.util.List;

/**
 * One step of a learning path: take a skill from one level to the next target.
 *
 * @param completedAt when the step was marked done, or {@code null} while it is to do
 */
public record PathStep(
        SkillRef skill,
        Level fromLevel,
        Level targetLevel,
        GapReason reason,
        int estimatedHours,
        List<SkillRef> prerequisites,
        StepStatus status,
        Instant completedAt) {

    public PathStep {
        prerequisites = List.copyOf(prerequisites);
    }

    static PathStep from(GapItem item) {
        return new PathStep(
                item.skill(), item.currentLevel(), item.targetLevel(), item.reason(), item.estimatedHours(),
                item.prerequisites(), StepStatus.TODO, null);
    }

    public boolean isDone() {
        return status == StepStatus.DONE;
    }

    PathStep markDone(Instant at) {
        return new PathStep(skill, fromLevel, targetLevel, reason, estimatedHours, prerequisites, StepStatus.DONE, at);
    }
}
