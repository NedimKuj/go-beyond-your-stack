package com.nedkuj.pathwise.agent.ask;

import com.nedkuj.pathwise.agent.Provenance;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/**
 * The coach's answer to a free-text question about a person's goal and path.
 *
 * @param question the question as asked
 * @param reply the answer, from Claude or written from the facts
 * @param subject the catalog skill asked about and where it stands, from the gap analysis; {@code null} if none
 * @param notInCatalog a skill asked about that Pathwise's catalog does not have; {@code null} if none
 * @param relevance how much the skill asked about matters for the goal
 * @param related catalog skills the answer ties in
 * @param provenance who answered, and why Claude did not when it did not
 */
public record CoachAnswer(
        String question,
        String reply,
        SkillFact subject,
        String notInCatalog,
        Relevance relevance,
        List<SkillRef> related,
        Provenance provenance) {

    public CoachAnswer {
        related = List.copyOf(related);
    }
}
