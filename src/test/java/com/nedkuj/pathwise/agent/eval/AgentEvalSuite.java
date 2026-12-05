package com.nedkuj.pathwise.agent.eval;

import com.nedkuj.pathwise.agent.GoalEvalCases;
import com.nedkuj.pathwise.agent.ask.CoachEvalCases;
import com.nedkuj.pathwise.agent.bite.BiteEvalCases;
import com.nedkuj.pathwise.agent.order.OrderEvalCases;
import com.nedkuj.pathwise.agent.quiz.QuizEvalCases;
import com.nedkuj.pathwise.agent.recovery.RecoveryEvalCases;
import com.nedkuj.pathwise.agent.skips.SkipsEvalCases;
import java.util.List;
import java.util.stream.Stream;

/** Every eval case, for every task the AI coach runs. */
final class AgentEvalSuite {

    private AgentEvalSuite() {
    }

    static List<EvalCase<?>> cases() {
        return Stream.of(
                        GoalEvalCases.cases(),
                        OrderEvalCases.cases(),
                        BiteEvalCases.cases(),
                        SkipsEvalCases.cases(),
                        QuizEvalCases.cases(),
                        RecoveryEvalCases.cases(),
                        CoachEvalCases.cases())
                .flatMap(List::stream)
                .toList();
    }
}
