package com.nedkuj.pathwise.agent.skips;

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
 * Adds to a person's head starts in their own terms: for each topic worth the time, how Java
 * differs from the Kotlin they know. The facts always come from the curated rules; the AI coach's
 * notes are added when it can write them, and left out when it can't. Notes Claude wrote are kept until the head
 * starts change.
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
            return new SkipExplanations(List.of(), Provenance.rulesOnly());
        }
        var key = new Key(profileId, headStarts);
        if (drill == FailureDrill.NONE && written.containsKey(key)) {
            return written.get(key);
        }

        var outcome = llm.ask(new ExplainSkipsTask(headStarts, profile.yearsOfExperience()), drill);
        var explanations = switch (outcome) {
            case LlmOutcome.Answered<List<SkipExplanation>> answered -> answered.value();
            case LlmOutcome.FellBack<List<SkipExplanation>> fellBack -> SkipExplanation.factsOnly(headStarts);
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
