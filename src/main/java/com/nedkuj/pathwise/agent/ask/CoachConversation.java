package com.nedkuj.pathwise.agent.ask;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * The last questions each profile asked the coach, so the conversation survives moving between
 * journey steps and a follow-up such as "and after that?" can be read against the questions before
 * it. Kept in memory, like the coach's other answers: a restart starts every conversation afresh.
 */
@Component
public class CoachConversation {

    static final int KEPT_PER_PROFILE = 10;
    private static final int MAX_PROFILES = 500;

    /** Least recently used profile first, so a full map drops the conversation idle the longest. */
    private final Map<UUID, Deque<CoachAnswer>> answers = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Deque<CoachAnswer>> eldest) {
            return size() > MAX_PROFILES;
        }
    };

    /** The profile's answers, newest first. */
    public synchronized List<CoachAnswer> history(UUID profileId) {
        var kept = answers.get(profileId);
        return kept == null ? List.of() : List.copyOf(kept);
    }

    synchronized void add(UUID profileId, CoachAnswer answer) {
        var kept = answers.computeIfAbsent(profileId, id -> new ArrayDeque<>());
        kept.addFirst(answer);
        while (kept.size() > KEPT_PER_PROFILE) {
            kept.removeLast();
        }
    }
}
