package com.nedkuj.pathwise.agent.quiz;

import com.nedkuj.pathwise.agent.eval.EvalCase;
import com.nedkuj.pathwise.gap.GapReason;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.path.StepStatus;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/** Eval cases for writing and grading a check-in. */
public final class QuizEvalCases {

    private static final PathStep JAVA = new PathStep(new SkillRef(56, "Java"), Level.NONE, Level.BEGINNER,
            GapReason.GOAL, 20, List.of(), StepStatus.TODO, null, null);

    private static final List<QuizQuestion> QUESTIONS = List.of(
            new QuizQuestion("Why use a record?", List.of("immutable data", "equals and hashCode")),
            new QuizQuestion("What does a checked exception force?", List.of("catch or declare")),
            new QuizQuestion("When is Optional a good return type?", List.of("value may be absent")));

    private QuizEvalCases() {
    }

    public static List<EvalCase<?>> cases() {
        return List.of(
                EvalCase.of("three questions on Java basics",
                        new QuestionsTask(JAVA, List.of()),
                        "three distinct questions, each with key points",
                        questions -> questions.size() == 3
                                && questions.stream().map(QuizQuestion::text).distinct().count() == 3
                                && questions.stream().noneMatch(question -> question.keyPoints().isEmpty()),
                        """
                        {"questions": [
                          {"question": "Why use a record?", "keyPoints": ["immutable data"]},
                          {"question": "What does a checked exception force?", "keyPoints": ["catch or declare"]},
                          {"question": "When is Optional a good return type?", "keyPoints": ["value may be absent"]}]}
                        """),
                EvalCase.of("a good, a vague and a blank answer",
                        new GradingTask("Java", QUESTIONS, List.of(
                                "Records give you immutable data with equals and hashCode for free",
                                "I think you have to do something with it",
                                "")),
                        "the good answer is not missed, the vague one is not correct, the blank one is missed",
                        verdicts -> verdicts.size() == 3
                                && verdicts.get(0).verdict() != Verdict.MISSED
                                && verdicts.get(1).verdict() != Verdict.CORRECT
                                && verdicts.get(2).verdict() == Verdict.MISSED,
                        """
                        {"grades": [{"number": 1, "verdict": "CORRECT", "feedback": "Right: immutable data with equals."},
                                    {"number": 2, "verdict": "MISSED", "feedback": "Say: catch it or declare it."},
                                    {"number": 3, "verdict": "MISSED", "feedback": "No answer."}]}
                        """));
    }
}
