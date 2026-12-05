package com.nedkuj.pathwise.agent.eval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.eval.EvalResult.Verdict;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.util.StringUtils;

/**
 * The eval suite against Claude itself: every case, several times, through the real gateway with
 * its timeout, checks, retries and backup model. It costs tokens, so it runs only when asked:
 *
 * <pre>
 * ANTHROPIC_API_KEY=... ./mvnw test -Dtest=AgentLiveEvalTest -Devals=live [-Devals.trials=3] [-Devals.minValid=80]
 * </pre>
 *
 * Writes {@code target/agent-evals/live.md}. It fails if an answer the checks accepted misses its
 * case's expectation more often than allowed, or if fewer than {@code evals.minValid} percent of
 * runs are valid (0 by default, so a first run only reports).
 */
@EnabledIfSystemProperty(named = "evals", matches = "live")
@SpringBootTest(properties = "pathwise.agent.enabled=true")
class AgentLiveEvalTest {

    @Autowired
    private LlmGateway gateway;

    @Test
    void runsEveryCaseAgainstClaude() {
        assumeTrue(StringUtils.hasText(System.getenv("ANTHROPIC_API_KEY")), "ANTHROPIC_API_KEY is not set");
        int trials = Integer.getInteger("evals.trials", 3);
        int minValidPercent = Integer.getInteger("evals.minValid", 0);

        var results = new ArrayList<EvalResult>();
        for (var evalCase : AgentEvalSuite.cases()) {
            for (int trial = 1; trial <= trials; trial++) {
                results.add(EvalRunner.run(gateway, evalCase, "run " + trial, FailureDrill.NONE));
            }
        }
        var report = new EvalReport("Agent evals, live (%d runs per case)".formatted(trials),
                "Every case put to Claude through the real gateway: main model, backup model, then the rules.",
                results);
        var file = report.write("live.md");
        System.out.println(report.markdown());
        System.out.println("Report written to " + file.toAbsolutePath());

        assertThat(100 * report.count(Verdict.VALID) / results.size())
                .as("valid runs, in percent; see %s", file)
                .isGreaterThanOrEqualTo(minValidPercent);
    }
}
