package com.nedkuj.pathwise.agent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Counts AI coach requests per caller in one-minute windows, so one profile cannot spend the whole
 * token budget or crowd out the calls everyone else is waiting on. It remembers the callers seen
 * most recently, up to a fixed number, so it cannot grow without bound.
 */
@Component
public class CoachRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int MAX_CALLERS = 10_000;

    private final Clock clock;
    private final int perMinute;
    private final Map<String, Window> windows = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Window> eldest) {
            return size() > MAX_CALLERS;
        }
    };

    CoachRateLimiter(Clock clock, AgentProperties properties) {
        this.clock = clock;
        this.perMinute = properties.requestsPerMinute();
    }

    /**
     * Lets one request from {@code caller} through, or refuses it.
     *
     * @throws CoachRateLimitedException if the caller has used up this minute's requests
     */
    public synchronized void acquire(String caller) {
        if (perMinute == 0) {
            return;
        }
        var now = clock.instant();
        var window = windows.get(caller);
        if (window == null || !now.isBefore(window.start().plus(WINDOW))) {
            windows.put(caller, new Window(now, 1));
            return;
        }
        if (window.count() >= perMinute) {
            throw new CoachRateLimitedException(perMinute, Duration.between(now, window.start().plus(WINDOW)));
        }
        windows.put(caller, new Window(window.start(), window.count() + 1));
    }

    private record Window(Instant start, int count) {
    }
}
