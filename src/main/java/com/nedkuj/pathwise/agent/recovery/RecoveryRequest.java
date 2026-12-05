package com.nedkuj.pathwise.agent.recovery;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Asks for a tighter plan after falling behind.
 *
 * @param missedWeeks how many weeks of learning were lost
 * @param note anything the coach should weigh, such as "I need Docker for work", or empty
 */
public record RecoveryRequest(@Min(1) @Max(8) int missedWeeks, @Size(max = 300) String note) {

    public RecoveryRequest {
        note = note == null ? "" : note.strip();
    }
}
