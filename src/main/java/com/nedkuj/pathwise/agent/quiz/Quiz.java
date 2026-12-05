package com.nedkuj.pathwise.agent.quiz;

import com.nedkuj.pathwise.agent.Provenance;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;
import java.util.UUID;

/**
 * A check-in before a step is marked done: three short questions on the step's skill. Answer them
 * with {@code POST /api/profiles/{id}/quizzes/{quizId}/answers}.
 *
 * @param questions the questions, in order; what a good answer covers is kept on the server
 * @param provenance whether Claude or the lesson plan wrote the questions, and why
 */
public record Quiz(UUID quizId, SkillRef skill, List<String> questions, Provenance provenance) {

    public Quiz {
        questions = List.copyOf(questions);
    }
}
