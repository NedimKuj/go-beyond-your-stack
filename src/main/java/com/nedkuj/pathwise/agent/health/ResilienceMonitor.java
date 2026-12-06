package com.nedkuj.pathwise.agent.health;

import com.nedkuj.pathwise.agent.AgentProperties;
import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.FallbackReason;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.TokenLedger;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Miss;
import com.nedkuj.pathwise.agent.health.ResilienceReport.ModelPanel;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Tally;
import com.nedkuj.pathwise.agent.health.ResilienceReport.TaskSpend;
import com.nedkuj.pathwise.agent.health.ResilienceReport.TaskTally;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.math.BigDecimal;
import java.math.MathContext;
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

/** Reads the gateway's metrics, breakers and token counts into a {@link ResilienceReport}. */
@Service
public class ResilienceMonitor {

    private static final String ANSWERS = "pathwise.agent.answers";
    private static final String ATTEMPTS = "pathwise.agent.llm.attempts";

    private final LlmGateway gateway;
    private final MeterRegistry meters;
    private final AgentActivity activity;
    private final TokenLedger ledger;
    private final Map<String, AgentProperties.Price> prices;
    private final Clock clock;

    ResilienceMonitor(
            LlmGateway gateway, MeterRegistry meters, AgentActivity activity, TokenLedger ledger,
            AgentProperties properties, Clock clock) {
        this.gateway = gateway;
        this.meters = meters;
        this.activity = activity;
        this.ledger = ledger;
        this.prices = properties.budget().prices();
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
        return new ResilienceReport(clock.instant(), overall, tasks, models(), misses(answers), activity.recent(), spend());
    }

    private ResilienceReport.Spend spend() {
        Map<String, TaskSpend> byTask = new TreeMap<>();
        for (var counter : meters.find(TokenLedger.TOKENS).counters()) {
            var id = counter.getId();
            byTask.merge(id.getTag("task"), taskSpend(id.getTag("task"), id.getTag("model"), id.getTag("direction"),
                    (long) counter.count()), TaskSpend::plus);
        }
        var tasks = byTask.values().stream()
                .sorted(Comparator.comparing(TaskSpend::costUsd).thenComparingLong(TaskSpend::totalTokens).reversed())
                .toList();
        var total = tasks.stream().reduce(new TaskSpend("all", 0, 0, BigDecimal.ZERO, true), TaskSpend::plus);
        return new ResilienceReport.Spend(tasks, total, ledger.today());
    }

    private TaskSpend taskSpend(String task, String model, String direction, long tokens) {
        boolean input = "input".equals(direction);
        var price = prices.get(model);
        var cost = price == null
                ? BigDecimal.ZERO
                : (input ? price.inputPerMillion() : price.outputPerMillion())
                        .multiply(BigDecimal.valueOf(tokens))
                        .divide(BigDecimal.valueOf(1_000_000), MathContext.DECIMAL64);
        return new TaskSpend(task, input ? tokens : 0, input ? 0 : tokens, cost, price != null);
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
