package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.path.PathChange;
import java.util.ArrayList;
import java.util.Map;

/**
 * A short notice shown after an action, carried across the redirect as a flash attribute.
 *
 * @param undo how to take the action back, or {@code null} when it can't be undone from the toast
 */
record Toast(Tone tone, String title, String message, Undo undo) {

    enum Tone {
        SUCCESS,
        INFO,
        ERROR
    }

    /**
     * A form the toast's Undo button posts.
     *
     * @param action the URL to post to
     * @param fields hidden form fields to send with it
     */
    record Undo(String action, Map<String, String> fields) {

        Undo {
            fields = Map.copyOf(fields);
        }
    }

    static Toast success(String title, String message) {
        return new Toast(Tone.SUCCESS, title, message, null);
    }

    static Toast info(String title, String message) {
        return new Toast(Tone.INFO, title, message, null);
    }

    static Toast error(String title, String message) {
        return new Toast(Tone.ERROR, title, message, null);
    }

    Toast withUndo(Undo undo) {
        return new Toast(tone, title, message, undo);
    }

    /** Says in one line what a replan did to the remaining path. */
    static Toast replanned(PathChange change) {
        var parts = new ArrayList<String>();
        if (!change.added().isEmpty()) {
            parts.add("+%d %s".formatted(change.added().size(), steps(change.added().size())));
        }
        if (!change.dropped().isEmpty()) {
            parts.add("−%d %s".formatted(change.dropped().size(), steps(change.dropped().size())));
        }
        if (!change.retargeted().isEmpty()) {
            parts.add("%d retargeted".formatted(change.retargeted().size()));
        }
        parts.add("%d h → %d h".formatted(change.remainingHoursBefore(), change.remainingHoursAfter()));
        parts.add("%d → %d weeks".formatted(change.weeksBefore(), change.weeksAfter()));
        return info("Path replanned · " + change.cause(), String.join(" · ", parts));
    }

    private static String steps(int count) {
        return count == 1 ? "step" : "steps";
    }
}
