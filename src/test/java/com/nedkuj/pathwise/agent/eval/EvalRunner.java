package com.nedkuj.pathwise.agent.eval;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.agent.LlmTask;
import com.nedkuj.pathwise.agent.eval.EvalResult.Verdict;

/** Puts one case to the gateway and grades the outcome. */
final class EvalRunner {

    private EvalRunner() {
    }

    static <R> EvalResult run(LlmGateway gateway, EvalCase<R> evalCase, String trial, FailureDrill drill) {
        var asked = ask(gateway, evalCase.task(), drill);
        var verdict = switch (asked.outcome()) {
            case LlmOutcome.Answered<R> answered ->
                    evalCase.meetsExpectation().test(answered.value()) ? Verdict.VALID : Verdict.WRONG;
            case LlmOutcome.FellBack<R> fellBack -> Verdict.FELL_BACK;
        };
        return new EvalResult(evalCase.taskName(), evalCase.name(), trial, verdict, asked.checked(), asked.rejected(),
                asked.outcome().provenance().fallbackReason(), asked.outcome().durationMillis());
    }

    private static <A, R> Asked<R> ask(LlmGateway gateway, LlmTask<A, R> task, FailureDrill drill) {
        var counted = new CountingTask<>(task);
        var outcome = gateway.ask(counted, drill);
        return new Asked<>(outcome, counted.checked(), counted.rejected());
    }

    private record Asked<R>(LlmOutcome<R> outcome, int checked, int rejected) {
    }
}
