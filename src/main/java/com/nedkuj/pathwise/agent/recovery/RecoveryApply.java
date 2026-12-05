package com.nedkuj.pathwise.agent.recovery;

import com.nedkuj.pathwise.goal.Requirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * A recovery plan the person accepts: goal skills to drop and to aim lower on.
 *
 * @param drop skill ids to take out of the goal
 * @param lower the lower level to aim for, per skill
 */
public record RecoveryApply(@NotNull List<@NotNull Integer> drop, @NotNull List<@Valid @NotNull Requirement> lower) {

    public RecoveryApply {
        drop = List.copyOf(drop);
        lower = List.copyOf(lower);
    }
}
