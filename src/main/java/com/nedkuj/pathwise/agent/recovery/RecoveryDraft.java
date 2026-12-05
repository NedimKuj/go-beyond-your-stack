package com.nedkuj.pathwise.agent.recovery;

import java.util.List;

/** A checked recovery plan, before its savings are worked out. */
record RecoveryDraft(List<RecoveryAction> actions, String message) {

    RecoveryDraft {
        actions = List.copyOf(actions);
    }
}
