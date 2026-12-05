package com.nedkuj.pathwise.agent.quiz;

import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.resource.Lesson;
import com.nedkuj.pathwise.resource.LessonKind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The check-in without the LLM: questions on lessons spread across the step's plan, graded by
 * whether the answer mentions their key words. Plain code, so it always answers the same way.
 */
final class LessonPlanQuiz {

    private static final int MIN_WORD = 4;
    /** Words in lesson titles that say nothing about the topic. */
    private static final Set<String> FILLER = Set.of(
            "with", "your", "from", "into", "first", "basics", "introduction", "using", "about", "part", "build", "write");

    private LessonPlanQuiz() {
    }

    static List<QuizQuestion> questions(PathStep step, List<Lesson> plan) {
        var lessons = plan.stream().filter(lesson -> lesson.kind() == LessonKind.LESSON).toList();
        var skill = step.skill().name();
        if (lessons.size() < QuestionsTask.QUESTIONS) {
            return List.of(
                    new QuizQuestion("What problem does %s solve, and when would you reach for it?".formatted(skill),
                            List.of(skill)),
                    new QuizQuestion("Describe something small you built or tried with %s while learning it.".formatted(skill),
                            List.of(skill)),
                    new QuizQuestion("What is one mistake people make with %s, and how do you avoid it?".formatted(skill),
                            List.of(skill)));
        }
        var picked = new ArrayList<QuizQuestion>();
        for (int i = 0; i < QuestionsTask.QUESTIONS; i++) {
            var lesson = lessons.get(i * (lessons.size() - 1) / (QuestionsTask.QUESTIONS - 1));
            picked.add(new QuizQuestion(
                    "In two or three sentences: what did “%s” teach you, and where would you use it?"
                            .formatted(lesson.title()),
                    keyWords(lesson.title(), skill)));
        }
        return picked;
    }

    static Verdicted grade(QuizQuestion question, String answer) {
        var text = answer == null ? "" : answer.strip().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) {
            return new Verdicted(Verdict.MISSED, "No answer given.");
        }
        var covered = question.keyPoints().stream()
                .filter(point -> text.contains(stem(point)))
                .toList();
        long words = Arrays.stream(text.split("\\s+")).count();
        if (covered.size() * 2 >= question.keyPoints().size() && words >= MIN_WORD) {
            return new Verdicted(Verdict.CORRECT, "Covers %s.".formatted(String.join(", ", covered)));
        }
        if (!covered.isEmpty() || words >= 2 * MIN_WORD) {
            var missing = question.keyPoints().stream().filter(point -> !covered.contains(point)).toList();
            return new Verdicted(Verdict.PARTLY, missing.isEmpty()
                    ? "Say a little more about it."
                    : "Also mention %s.".formatted(String.join(", ", missing)));
        }
        return new Verdicted(Verdict.MISSED, "Try naming %s.".formatted(String.join(", ", question.keyPoints())));
    }

    /** The meaningful words of a lesson title, with the skill's name as a last resort. */
    private static List<String> keyWords(String title, String skill) {
        var words = Arrays.stream(title.split("[^\\p{L}\\p{N}#+]+"))
                .filter(word -> word.length() >= MIN_WORD)
                .filter(word -> !FILLER.contains(word.toLowerCase(Locale.ROOT)))
                .distinct()
                .limit(3)
                .toList();
        return words.isEmpty() ? List.of(skill) : words;
    }

    /** A loose stem, so "records" matches "record" and "classes" matches "class". */
    private static String stem(String point) {
        var lower = point.toLowerCase(Locale.ROOT);
        return lower.length() > 5 ? lower.substring(0, lower.length() - 2) : lower;
    }
}
