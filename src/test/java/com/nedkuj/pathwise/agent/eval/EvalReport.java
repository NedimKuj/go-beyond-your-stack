package com.nedkuj.pathwise.agent.eval;

import com.nedkuj.pathwise.agent.eval.EvalResult.Verdict;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Rates per task over a set of eval runs: the share of runs a model answered rightly, answered
 * wrongly, or left to the rules, and the share of model answers the checks threw out as invented
 * or malformed. Renders as Markdown for {@code target/agent-evals/}.
 */
record EvalReport(String title, String note, List<EvalResult> results) {

    EvalReport {
        results = List.copyOf(results);
    }

    long count(Verdict verdict) {
        return results.stream().filter(result -> result.verdict() == verdict).count();
    }

    String markdown() {
        var lines = new ArrayList<String>();
        lines.add("# " + title);
        lines.add("");
        lines.add(note);
        lines.add("");
        lines.add("| Task | Runs | Valid | Wrong | Fell back | Model answers | Rejected as invented or malformed | Mean ms |");
        lines.add("|---|---:|---:|---:|---:|---:|---:|---:|");
        Map<String, List<EvalResult>> byTask = new TreeMap<>(results.stream()
                .collect(Collectors.groupingBy(EvalResult::task)));
        byTask.forEach((task, runs) -> lines.add(row(task, runs)));
        lines.add(row("**all**", results));
        lines.add("");
        lines.add("Valid: a model answered, the checks accepted it and it met the case's expectation. "
                + "Wrong: accepted but missed the expectation. Rejected: answers the checks threw out before anyone saw them.");
        lines.add("");
        lines.add("| Case | Run | Verdict | Model answers | Rejected | Main model missed because | ms |");
        lines.add("|---|---|---|---:|---:|---|---:|");
        for (var result : results) {
            lines.add("| %s: %s | %s | %s | %d | %d | %s | %d |".formatted(
                    result.task(), result.caseName(), result.trial(), result.verdict(), result.modelAnswers(),
                    result.rejectedAnswers(), result.reason() == null ? "" : result.reason().label(),
                    result.durationMillis()));
        }
        return String.join("\n", lines) + "\n";
    }

    /** Writes the report under {@code target/agent-evals/} and returns where. */
    Path write(String fileName) {
        var file = Path.of("target", "agent-evals", fileName);
        try {
            Files.createDirectories(file.getParent());
            return Files.writeString(file, markdown());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String row(String task, List<EvalResult> runs) {
        int answers = runs.stream().mapToInt(EvalResult::modelAnswers).sum();
        int rejected = runs.stream().mapToInt(EvalResult::rejectedAnswers).sum();
        long mean = Math.round(runs.stream().mapToLong(EvalResult::durationMillis).average().orElse(0));
        return "| %s | %d | %s | %s | %s | %d | %s | %d |".formatted(task, runs.size(),
                share(runs, Verdict.VALID), share(runs, Verdict.WRONG), share(runs, Verdict.FELL_BACK),
                answers, percent(rejected, answers), mean);
    }

    private static String share(List<EvalResult> runs, Verdict verdict) {
        return percent(runs.stream().filter(run -> run.verdict() == verdict).count(), runs.size());
    }

    private static String percent(long part, long whole) {
        return whole == 0 ? "n/a" : String.format(Locale.ROOT, "%.0f%%", 100.0 * part / whole);
    }
}
