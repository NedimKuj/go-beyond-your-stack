package com.nedkuj.pathwise.daily;

import com.nedkuj.pathwise.resource.Lesson;
import com.nedkuj.pathwise.resource.LessonKind;
import java.util.ArrayList;
import java.util.List;

/**
 * A step's lesson plan laid out as daily sessions. Each lesson takes as many sessions as its minutes
 * need; the projects at the end share whatever sessions the step's estimate has left, and always get
 * at least one each.
 */
final class Syllabus {

    private final List<Lesson> lessons;
    private final List<Lesson> projects;
    private final List<Integer> lessonSessions;
    private final int lessonTotal;

    private Syllabus(List<Lesson> plan, int minutesPerDay) {
        this.lessons = plan.stream().filter(lesson -> lesson.kind() == LessonKind.LESSON).toList();
        this.projects = plan.stream().filter(lesson -> lesson.kind() == LessonKind.PROJECT).toList();
        this.lessonSessions = lessons.stream().map(lesson -> Math.ceilDiv(lesson.minutes(), minutesPerDay)).toList();
        this.lessonTotal = lessonSessions.stream().mapToInt(Integer::intValue).sum();
    }

    /** Lays out a plan; with a head start, the lessons marked as basics are left out. */
    static Syllabus of(List<Lesson> plan, boolean headStart, int minutesPerDay) {
        var kept = headStart ? plan.stream().filter(lesson -> !lesson.basics()).toList() : plan;
        return new Syllabus(kept, minutesPerDay);
    }

    /** Sessions for the whole step: the estimate, or more when the lessons alone need more. */
    int sessions(int estimatedSessions) {
        return Math.max(estimatedSessions, lessonTotal + projects.size());
    }

    /** What to do in the given session of a step that takes {@code sessions} in all. */
    BiteActivity at(int session, int sessions) {
        int of = lessons.size() + projects.size();
        int start = 0;
        for (int i = 0; i < lessons.size(); i++) {
            int length = lessonSessions.get(i);
            if (session <= start + length) {
                return activity(lessons.get(i), i + 1, of, session - start, length);
            }
            start += length;
        }
        var shares = shares(sessions - lessonTotal);
        for (int j = 0; j < projects.size(); j++) {
            if (session <= start + shares.get(j) || j == projects.size() - 1) {
                return activity(projects.get(j), lessons.size() + j + 1, of, session - start, shares.get(j));
            }
            start += shares.get(j);
        }
        throw new IllegalStateException("A syllabus always ends with a project");
    }

    private List<Integer> shares(int projectSessions) {
        int count = projects.size();
        var shares = new ArrayList<Integer>(count);
        for (int j = 0; j < count; j++) {
            shares.add(projectSessions / count + (j < projectSessions % count ? 1 : 0));
        }
        return shares;
    }

    private static BiteActivity activity(Lesson lesson, int number, int of, int part, int parts) {
        return new BiteActivity(
                lesson.title(), lesson.url(), lesson.host(), lesson.task(), lesson.kind(), number, of, part, parts);
    }
}
