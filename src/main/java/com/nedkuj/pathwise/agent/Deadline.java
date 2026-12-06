package com.nedkuj.pathwise.agent;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * The time one task has left, over every attempt and model. Read from {@link System#nanoTime()}, so a
 * clock change during a call does not stretch or cut the budget.
 */
record Deadline(long startedNanos, long endNanos) {

    /** A deadline {@code budget} from now. */
    static Deadline in(Duration budget) {
        long now = System.nanoTime();
        return new Deadline(now, now + budget.toNanos());
    }

    /** The time left, never negative. */
    Duration remaining() {
        return Duration.ofNanos(Math.max(0, endNanos - System.nanoTime()));
    }

    boolean passed() {
        return !remaining().isPositive();
    }

    /** The shorter of {@code timeout} and the time left. */
    Duration cap(Duration timeout) {
        var left = remaining();
        return left.compareTo(timeout) < 0 ? left : timeout;
    }

    long elapsedMillis() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
    }
}
