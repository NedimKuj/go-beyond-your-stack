package com.nedkuj.pathwise.agent.recovery;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A recovery plan without the LLM: works back from the end of the path, aiming one level lower on
 * each goal skill or dropping it when it can go no lower, until the lost hours are won back.
 * Skills another remaining step needs are left alone. Plain code, so it always answers the same way.
 */
final class LatestFirstRecovery {

    private LatestFirstRecovery() {
    }

    static RecoveryDraft plan(RecoveryOptions options, int hoursToRecover) {
        int now = options.hoursNow();
        var actions = new ArrayList<RecoveryAction>();
        var steps = new ArrayList<>(options.todo());
        Collections.reverse(steps);
        for (var step : steps) {
            if (actions.size() == RecoveryTask.MAX_ACTIONS || now - options.hoursWith(actions) >= hoursToRecover) {
                break;
            }
            int id = step.skill().id();
            if (!options.isGoalStep(id)) {
                continue;
            }
            var lower = options.lowerLevelFor(id);
            var action = lower == null
                    ? new RecoveryAction(step.skill(), RecoveryKind.DROP, step.targetLevel(), null,
                            "It comes last on the path, so dropping it touches nothing else.")
                    : new RecoveryAction(step.skill(), RecoveryKind.LOWER, step.targetLevel(), lower,
                            "One level lower still covers day-to-day use.");
            var tried = new ArrayList<>(actions);
            tried.add(action);
            if (options.problemsWith(tried).isEmpty() && options.hoursWith(tried) < options.hoursWith(actions)) {
                actions.add(action);
            }
        }
        if (actions.isEmpty()) {
            return new RecoveryDraft(List.of(),
                    "Every remaining step is needed for the goal, so nothing can be given up. "
                            + "The finish date moves out instead.");
        }
        int saved = now - options.hoursWith(actions);
        return new RecoveryDraft(actions, "This wins back %d of the %d hours you lost, by trimming from the end of the path. "
                .formatted(Math.min(saved, hoursToRecover), hoursToRecover)
                + "The core of your goal stays as it is.");
    }
}
