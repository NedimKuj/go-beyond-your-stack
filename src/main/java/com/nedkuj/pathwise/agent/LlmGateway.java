package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.agent.TierResult.ModelSignal;
import com.nedkuj.pathwise.agent.TierResult.Unusable;
import com.nedkuj.pathwise.agent.TierResult.Usable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The one way the agent talks to the LLM. Every {@link LlmTask} gets the same guard rails: a time
 * budget for the whole task, the attempts and retries of {@link ModelAttempts}, and a circuit breaker
 * per model, shared by all tasks, since a model that is down is down for all of them.
 *
 * <p>Answers degrade in tiers ({@link ModelTiers}): the main model first, then the backup Claude model
 * when one is set, then Gemini when its key is set, then the caller's own rules. A failure that holds
 * for a whole provider, such as a rejected key, skips that provider's other models but not the next
 * provider's; one that holds for Pathwise itself, such as the daily token budget, skips them all. The
 * outcome says which tier answered and why the ones before it did not.
 */
@Service
public class LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(LlmGateway.class);

    private final AgentProperties properties;
    private final ModelTiers tiers;
    private final ModelAttempts attempts;
    private final TokenLedger ledger;
    private final AgentMetrics metrics;

    LlmGateway(
            AgentProperties properties,
            ModelTiers tiers,
            ModelAttempts attempts,
            TokenLedger ledger,
            AgentMetrics metrics) {
        this.properties = properties;
        this.tiers = tiers;
        this.attempts = attempts;
        this.ledger = ledger;
        this.metrics = metrics;
    }

    /**
     * Asks the main model, then each backup in turn, or plays a simulated failure in place of the provider call.
     *
     * @param drill a failure to simulate, or {@link FailureDrill#NONE} to call the provider
     * @throws DrillsDisabledException if a drill is asked for while drills are off
     */
    public <A, R> LlmOutcome<R> ask(LlmTask<A, R> task, FailureDrill drill) {
        if (drill != FailureDrill.NONE && !properties.drills()) {
            throw new DrillsDisabledException(drill);
        }
        var deadline = Deadline.in(properties.totalTimeout());
        var notices = new ArrayList<String>();
        FallbackReason missedBecause = null;
        var providersOut = EnumSet.noneOf(Provider.class);

        for (var tier : tiers.inOrder()) {
            if (providersOut.contains(tier.provider())) {
                continue;
            }
            var tierNotices = new ArrayList<String>();
            var result = askIfAvailable(task, tier, drill.on(tier.source()), deadline, tierNotices);
            notices.addAll(tier.isMain()
                    ? tierNotices
                    : tierNotices.stream().map(notice -> "Backup model %s: %s".formatted(tier.model(), notice)).toList());
            FallbackReason reason;
            switch (result) {
                case Usable<R>(var value) -> {
                    long millis = deadline.elapsedMillis();
                    metrics.answered(task, tier.source(), tier.model(), missedBecause, millis, drill, notices);
                    log.info("LLM task {} answered by {} in {} ms (drill: {})", task.name(), tier.model(), millis, drill);
                    return new LlmOutcome.Answered<>(value, tier.source(), tier.model(), missedBecause, notices, millis);
                }
                case Unusable<R> unusable -> reason = unusable.reason();
            }
            missedBecause = Objects.requireNonNullElse(missedBecause, reason);
            if (reason.holdsForEveryModel() || deadline.passed()) {
                break;
            }
            if (!reason.anotherModelMayHelp()) {
                providersOut.add(tier.provider());
            }
        }

        long millis = deadline.elapsedMillis();
        metrics.answered(task, AnswerSource.FALLBACK, null, missedBecause, millis, drill, notices);
        notices.add(task.fallbackNote());
        log.info("LLM task {} fell back ({}, drill: {}) after {} ms", task.name(), missedBecause, drill, millis);
        return new LlmOutcome.FellBack<>(missedBecause, notices, millis);
    }

    /** Each model the gateway asks, main model first, with its circuit breaker's state. */
    public List<ModelHealth> models() {
        return tiers.inOrder().stream()
                .map(tier -> new ModelHealth(tier.source(), tier.model(), tier.breaker().state(),
                        tier.breaker().consecutiveFailures(), tier.breaker().remainingOpen()))
                .toList();
    }

    /** The circuit breaker of one tier; empty when that tier is not set up. */
    Optional<LlmCircuitBreaker> breakerFor(AnswerSource source) {
        return tiers.find(source).map(ModelTier::breaker);
    }

    /** Asks {@code tier} if nothing rules it out, and tells its circuit breaker how the call went. */
    private <A, R> TierResult<R> askIfAvailable(
            LlmTask<A, R> task, ModelTier tier, FailureDrill drill, Deadline deadline, List<String> notices) {
        return unavailableBecause(tier, drill, notices)
                .<TierResult<R>>map(reason -> new Unusable<>(reason, ModelSignal.NONE))
                .orElseGet(() -> askThroughBreaker(task, tier, drill, deadline, notices));
    }

    private <A, R> TierResult<R> askThroughBreaker(
            LlmTask<A, R> task, ModelTier tier, FailureDrill drill, Deadline deadline, List<String> notices) {
        var breaker = tier.breaker();
        if (!breaker.tryAcquire()) {
            notices.add("%s is paused for %d more seconds after %d failed calls in a row."
                    .formatted(tier.provider().displayName(), Math.max(1, breaker.remainingOpen().toSeconds()),
                            breaker.consecutiveFailures()));
            return new Unusable<>(FallbackReason.CIRCUIT_OPEN, ModelSignal.NONE);
        }

        TierResult<R> result;
        try {
            result = attempts.ask(task, tier, drill, deadline, notices);
        } catch (RuntimeException e) {
            // The breaker must always hear back after tryAcquire, or a half-open breaker waits forever.
            log.warn("LLM task {} failed unexpectedly", task.name(), e);
            notices.add("The LLM call failed unexpectedly: %s.".formatted(ModelAttempts.describe(e)));
            result = new Unusable<>(FallbackReason.PROVIDER_ERROR, ModelSignal.DOWN);
        }
        report(result, tier);
        return result;
    }

    /**
     * Why {@code tier} can't be asked at all: the LLM is off, its key is missing or today's tokens are
     * spent. A drill never reaches the provider, so it runs whatever these say.
     */
    private Optional<FallbackReason> unavailableBecause(ModelTier tier, FailureDrill drill, List<String> notices) {
        if (drill != FailureDrill.NONE) {
            return Optional.empty();
        }
        if (!properties.enabled()) {
            notices.add("The LLM is switched off.");
            return Optional.of(FallbackReason.SWITCHED_OFF);
        }
        if (!tier.keySet()) {
            notices.add("No %s is set.".formatted(tier.provider().keyVariable()));
            return Optional.of(FallbackReason.NO_API_KEY);
        }
        if (!ledger.withinBudget()) {
            var today = ledger.today();
            notices.add("Today's token budget is spent: %,d of %,d tokens.".formatted(today.spent(), today.cap()));
            return Optional.of(FallbackReason.BUDGET_SPENT);
        }
        return Optional.empty();
    }

    private void report(TierResult<?> result, ModelTier tier) {
        var breaker = tier.breaker();
        switch (result) {
            case Usable<?> usable -> breaker.recordSuccess();
            case Unusable<?> unusable -> {
                switch (unusable.signal()) {
                    // The model answered, just not usefully: it is up, so the breaker should not trip on it.
                    case UP -> breaker.recordSuccess();
                    case DOWN -> {
                        breaker.recordFailure();
                        if (breaker.state() == CircuitState.OPEN) {
                            log.warn("LLM circuit breaker for {} opened after {} failed calls; skipping it for {}",
                                    tier.model(), breaker.consecutiveFailures(), properties.circuitBreaker().openFor());
                        }
                    }
                    // The call never reached the model, so it says nothing about the model's health.
                    case NONE -> breaker.release();
                }
            }
        }
    }
}
