package com.nedkuj.pathwise.agent.health;

import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.FallbackReason;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Miss;
import com.nedkuj.pathwise.agent.health.ResilienceReport.ModelPanel;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Tally;
import com.nedkuj.pathwise.agent.health.ResilienceReport.TaskTally;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Reads the gateway's metrics and breakers into a {@link ResilienceReport}. */
@Service
public class ResilienceMonitor {

    private static final String ANSWERS = "pathwise.agent.answers";
    private static final String ATTEMPTS = "pathwise.agent.llm.attempts";

    private final LlmGateway gateway;
    private final MeterRegistry meters;
    private final AgentActivity activity;
    private final Clock clock;

    ResilienceMonitor(LlmGateway gateway, MeterRegistry meters, AgentActivity activity, Clock clock) {
        this.gateway = gateway;
        this.meters = meters;
        this.activity = activity;
        this.clock = clock;
    }

    public ResilienceReport report() {
        var answers = meters.find(ANSWERS).counters();
        Map<String, Tally> byTask = new TreeMap<>();
        for (var counter : answers) {
            byTask.merge(counter.getId().getTag("task"), tally(counter), Tally::plus);
        }
        var overall = byTask.values().stream().reduce(Tally.NONE, Tally::plus);
        var tasks = byTask.entrySet().stream().map(entry -> new TaskTally(entry.getKey(), entry.getValue())).toList();
        return new ResilienceReport(clock.instant(), overall, tasks, models(), misses(answers), activity.recent());
    }

    private List<ModelPanel> models() {
        var attempts = meters.find(ATTEMPTS).timers();
        return gateway.models().stream()
                .map(health -> {
                    var mine = attempts.stream().filter(timer -> health.model().equals(timer.getId().getTag("model"))).toList();
                    long calls = mine.stream().mapToLong(Timer::count).sum();
                    long succeeded = mine.stream()
                            .filter(timer -> "success".equals(timer.getId().getTag("outcome")))
                            .mapToLong(Timer::count)
                            .sum();
                    double totalMillis = mine.stream().mapToDouble(timer -> timer.totalTime(TimeUnit.MILLISECONDS)).sum();
                    double maxMillis = mine.stream().mapToDouble(timer -> timer.max(TimeUnit.MILLISECONDS)).max().orElse(0);
                    return new ModelPanel(health, calls, succeeded,
                            calls == 0 ? 0 : Math.round(totalMillis / calls), Math.round(maxMillis));
                })
                .toList();
    }

    private static List<Miss> misses(Collection<Counter> answers) {
        return answers.stream()
                .filter(counter -> !"none".equals(counter.getId().getTag("reason")))
                .collect(Collectors.groupingBy(counter -> reason(counter.getId().getTag("reason")),
                        Collectors.summingLong(counter -> (long) counter.count())))
                .entrySet().stream()
                .map(entry -> new Miss(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingLong(Miss::count).reversed().thenComparing(Miss::reason))
                .toList();
    }

    private static Tally tally(Counter counter) {
        long count = (long) counter.count();
        return switch (source(counter.getId().getTag("source"))) {
            case LLM -> new Tally(count, 0, 0);
            case BACKUP_LLM, GEMINI -> new Tally(0, count, 0);
            case FALLBACK -> new Tally(0, 0, count);
        };
    }

    private static AnswerSource source(String tag) {
        return AnswerSource.valueOf(tag.toUpperCase(Locale.ROOT));
    }

    private static FallbackReason reason(String tag) {
        return FallbackReason.valueOf(tag.toUpperCase(Locale.ROOT));
    }
}
