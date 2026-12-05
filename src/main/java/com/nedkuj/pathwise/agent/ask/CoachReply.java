package com.nedkuj.pathwise.agent.ask;

import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/**
 * A checked answer to one question, from the model or from the facts alone.
 *
 * @param subject the catalog skill asked about, with what the code knows about it; {@code null} if none
 * @param notInCatalog the name of a skill asked about that the catalog does not have; {@code null} if none
 * @param related catalog skills the answer ties in
 */
record CoachReply(String reply, SkillFact subject, String notInCatalog, Relevance relevance, List<SkillRef> related) {

    CoachReply {
        related = List.copyOf(related);
    }
}
