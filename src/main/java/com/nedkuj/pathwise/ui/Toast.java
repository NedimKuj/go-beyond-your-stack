package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.path.PathChange;
import java.util.ArrayList;

/** A short notice shown after an action, carried across the redirect as a flash attribute. */
record Toast(Tone tone, String title, String message) {

    enum Tone {
        SUCCESS,
        INFO,
        ERROR
    }

    static Toast success(String title, String message) {
        return new Toast(Tone.SUCCESS, title, message);
    }

    static Toast info(String title, String message) {
        return new Toast(Tone.INFO, title, message);
    }

    static Toast error(String title, String message) {
        return new Toast(Tone.ERROR, title, message);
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
