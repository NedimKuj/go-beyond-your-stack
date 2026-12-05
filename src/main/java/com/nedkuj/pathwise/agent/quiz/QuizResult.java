package com.nedkuj.pathwise.agent.quiz;

import com.nedkuj.pathwise.agent.Provenance;
import com.nedkuj.pathwise.path.ProgressReport;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/**
 * A graded check-in.
 *
 * @param score points out of the number of questions; a partly right answer counts half
 * @param passed whether the score reached the pass mark, so the step was marked done
 * @param progress where the person stands after the step was marked done; {@code null} when not passed
 * @param provenance whether Claude or keyword matching graded it, and why
 */
public record QuizResult(
        SkillRef skill,
        double score,
        int outOf,
        boolean passed,
        List<GradedAnswer> answers,
        ProgressReport progress,
        Provenance provenance) {

    public QuizResult {
        answers = List.copyOf(answers);
    }
}
