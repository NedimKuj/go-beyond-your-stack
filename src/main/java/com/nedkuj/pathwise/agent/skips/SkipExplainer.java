package com.nedkuj.pathwise.agent.skips;

import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.agent.Provenance;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.gap.HeadStart;
import com.nedkuj.pathwise.profile.ProfileService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Explains a person's head starts in their own terms: why their Kotlin carries over to Java, and
 * what is really different. Claude writes it from the curated rules; when it can't, the rules' own
 * notes are shown. Explanations Claude wrote are kept until the head starts change.
 */
@Service
public class SkipExplainer {

    private static final int MAX_CACHED = 200;

    private final LlmGateway llm;
    private final ProfileService profiles;
    private final GapAnalyzer analyzer;
    private final Map<Key, SkipExplanations> written = new ConcurrentHashMap<>();

    SkipExplainer(LlmGateway llm, ProfileService profiles, GapAnalyzer analyzer) {
        this.llm = llm;
        this.profiles = profiles;
        this.analyzer = analyzer;
    }

    /** @throws com.nedkuj.pathwise.agent.DrillsDisabledException if a drill is asked for while drills are off */
    public SkipExplanations explain(UUID profileId, FailureDrill drill) {
        var profile = profiles.get(profileId);
        var headStarts = analyzer.analyze(profile).headStarts();
        if (headStarts.isEmpty()) {
            return new SkipExplanations(List.of(), new Provenance(AnswerSource.FALLBACK, null, List.of(), 0));
        }
        var key = new Key(profileId, headStarts);
        if (drill == FailureDrill.NONE && written.containsKey(key)) {
            return written.get(key);
        }

        var outcome = llm.ask(new ExplainSkipsTask(headStarts, profile.yearsOfExperience()), drill);
        var explanations = switch (outcome) {
            case LlmOutcome.Answered<List<SkipExplanation>> answered -> answered.value();
            case LlmOutcome.FellBack<List<SkipExplanation>> fellBack -> ExplainSkipsTask.curated(headStarts);
        };
        var result = new SkipExplanations(explanations, outcome.provenance());
        if (drill == FailureDrill.NONE && result.provenance().byLlm()) {
            if (written.size() >= MAX_CACHED) {
                written.clear();
            }
            written.put(key, result);
        }
        return result;
    }

    private record Key(UUID profileId, List<HeadStart> headStarts) {
    }
}
