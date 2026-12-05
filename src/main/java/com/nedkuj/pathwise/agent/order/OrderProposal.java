package com.nedkuj.pathwise.agent.order;

import com.nedkuj.pathwise.agent.Provenance;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/**
 * The coach's answer to a push-back on the step order. Nothing changes until the person accepts it,
 * by sending {@code proposedOrder}'s ids to {@code PUT /api/profiles/{id}/path/order}.
 *
 * @param request what the person wrote
 * @param reply what the coach says back: the change it made, or why the order stays
 * @param changed whether the proposed order differs from the current one
 * @param currentOrder the remaining steps as they are now
 * @param proposedOrder the remaining steps as the coach proposes them; always keeps prerequisites first
 * @param provenance whether Claude or the prerequisite rules answered, and why
 */
public record OrderProposal(
        String request,
        String reply,
        boolean changed,
        List<SkillRef> currentOrder,
        List<SkillRef> proposedOrder,
        Provenance provenance) {

    public OrderProposal {
        currentOrder = List.copyOf(currentOrder);
        proposedOrder = List.copyOf(proposedOrder);
    }

    /** The proposed order as skill ids, ready to send back to accept it. */
    public List<Integer> proposedSkillIds() {
        return proposedOrder.stream().map(SkillRef::id).toList();
    }
}
