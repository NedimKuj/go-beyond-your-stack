package com.nedkuj.pathwise.agent.health;

import com.nedkuj.pathwise.agent.AgentAnswer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** The last few agent answers, newest first, for the resilience panel's live feed. */
@Component
class AgentActivity {

    static final int KEPT = 12;

    private final Deque<AgentAnswer> recent = new ArrayDeque<>(KEPT);

    @EventListener
    synchronized void record(AgentAnswer answer) {
        if (recent.size() == KEPT) {
            recent.removeLast();
        }
        recent.addFirst(answer);
    }

    synchronized List<AgentAnswer> recent() {
        return List.copyOf(recent);
    }
}
