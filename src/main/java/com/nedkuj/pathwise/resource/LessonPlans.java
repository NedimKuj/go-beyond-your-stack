package com.nedkuj.pathwise.resource;

import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Ordered lesson plans for the skills that have one, checked at startup: every skill must exist,
 * every link must be https, every lesson needs a title, a task and its minutes, and every plan ends
 * with at least one project.
 */
public final class LessonPlans {

    private final Map<Integer, List<Lesson>> bySkill;

    public LessonPlans(List<Entry> entries, SkillGraph graph) {
        for (var entry : entries) {
            graph.requireKnown(entry.skillId());
            entry.lessons().forEach(lesson -> check(entry.skillId(), lesson));
            if (entry.lessons().stream().noneMatch(lesson -> lesson.kind() == LessonKind.PROJECT)) {
                throw new IllegalArgumentException("Lesson plan for skill %d needs a project".formatted(entry.skillId()));
            }
        }
        this.bySkill = entries.stream()
                .collect(Collectors.toUnmodifiableMap(Entry::skillId, Entry::lessons, (a, b) -> {
                    throw new IllegalArgumentException("Skill listed twice in the lesson plans");
                }));
    }

    /** The skill's lessons and projects in order; empty when it has no plan. */
    public List<Lesson> forSkill(int skillId) {
        return bySkill.getOrDefault(skillId, List.of());
    }

    private static void check(int skillId, Lesson lesson) {
        if (lesson.title() == null || lesson.title().isBlank() || lesson.task() == null || lesson.task().isBlank()) {
            throw new IllegalArgumentException("Lesson without a title or task for skill " + skillId);
        }
        if (!"https".equals(lesson.url().getScheme()) || lesson.url().getHost() == null) {
            throw new IllegalArgumentException("Lesson link must be an https URL: " + lesson.url());
        }
        if (lesson.kind() == LessonKind.LESSON && lesson.minutes() < 1) {
            throw new IllegalArgumentException("Lesson needs its minutes: " + lesson.title());
        }
    }

    /** One skill's plan as the catalog file lists it. */
    public record Entry(int skillId, List<Lesson> lessons) {

        public Entry {
            lessons = List.copyOf(lessons);
        }
    }
}
