package com.nedkuj.pathwise.agent.health;

import com.nedkuj.pathwise.agent.CircuitState;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.TokenLedger;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * The AI coach in {@code /actuator/health}, as {@code aiCoach}: each model's circuit breaker and
 * today's tokens. It always reports UP, since the built-in rules answer whatever the models do; a
 * paused model shows as {@code degraded}, so a monitor can warn without taking the app out of service.
 */
@Component
class AiCoachHealthIndicator implements HealthIndicator {

    private final LlmGateway gateway;
    private final TokenLedger ledger;

    AiCoachHealthIndicator(LlmGateway gateway, TokenLedger ledger) {
        this.gateway = gateway;
        this.ledger = ledger;
    }

    @Override
    public Health health() {
        var models = new LinkedHashMap<String, Object>();
        boolean degraded = false;
        for (var model : gateway.models()) {
            degraded |= model.circuit() != CircuitState.CLOSED;
            models.put(model.model(), Map.of(
                    "tier", model.tier().name(),
                    "circuit", model.circuit().name(),
                    "consecutiveFailures", model.consecutiveFailures(),
                    "pausedForSeconds", model.pausedFor().toSeconds()));
        }
        var today = ledger.today();
        return Health.up()
                .withDetail("degraded", degraded)
                .withDetail("models", models)
                .withDetail("tokensToday", today.spent())
                .withDetail("dailyTokenCap", today.cap())
                .withDetail("withinBudget", ledger.withinBudget())
                .build();
    }
}
