package com.nedkuj.pathwise.agent.recovery;

import com.nedkuj.pathwise.agent.Provenance;
import com.nedkuj.pathwise.goal.Requirement;
import java.util.List;

/**
 * A tighter plan after a missed week. Nothing changes until the person accepts it, by sending
 * {@link #toApply()} to {@code POST /api/profiles/{id}/recovery/apply}.
 *
 * @param hoursToRecover the hours lost: missed weeks times hours a week
 * @param actions the goal skills to drop or aim lower on; empty when nothing can be given up
 * @param message what the coach says about the trade-off
 * @param hoursBefore hours left on the path now
 * @param hoursAfter hours left with the plan
 */
public record RecoveryProposal(
        int missedWeeks,
        int hoursToRecover,
        List<RecoveryAction> actions,
        String message,
        int hoursBefore,
        int hoursAfter,
        int weeksBefore,
        int weeksAfter,
        Provenance provenance) {

    public RecoveryProposal {
        actions = List.copyOf(actions);
    }

    /** The plan as a request body that accepts it. */
    public RecoveryApply toApply() {
        return new RecoveryApply(
                actions.stream().filter(action -> action.kind() == RecoveryKind.DROP).map(action -> action.skill().id()).toList(),
                actions.stream()
                        .filter(action -> action.kind() == RecoveryKind.LOWER)
                        .map(action -> new Requirement(action.skill().id(), action.to()))
                        .toList());
    }
}
