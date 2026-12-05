package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.goal.ProjectGoal;
import java.util.List;

/**
 * What Pathwise made of a free-text goal.
 *
 * @param model the Claude model that mapped the goal; {@code null} when the keyword fallback did
 * @param fallbackReason why the main model did not answer, in words for the person; {@code null} when it did
 * @param goal ready to store on a profile; its requirements are the suggested skills
 * @param notices what went wrong on the way, such as a failed LLM call or skills that were dropped;
 *     empty when the LLM answered cleanly
 */
public record GoalInterpretation(
        String text,
        AnswerSource source,
        String model,
        FallbackReason fallbackReason,
        String summary,
        List<SuggestedSkill> skills,
        ProjectGoal goal,
        List<String> notices,
        long durationMillis) {

    public GoalInterpretation {
        skills = List.copyOf(skills);
        notices = List.copyOf(notices);
    }
}
