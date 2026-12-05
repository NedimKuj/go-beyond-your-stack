package com.nedkuj.pathwise.agent.ask;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Answers free-text questions about a person's goal and path, such as "What about Kafka?" or "Why
 * is SQL on my path?". Claude answers from the gap analysis and the catalog, and can judge skills
 * the catalog doesn't have; when it can't answer, the facts answer alone.
 */
@Service
public class QuestionCoach {

    private final LlmGateway llm;
    private final ProfileService profiles;
    private final GapAnalyzer analyzer;
    private final SkillGraph graph;

    QuestionCoach(LlmGateway llm, ProfileService profiles, GapAnalyzer analyzer, SkillGraph graph) {
        this.llm = llm;
        this.profiles = profiles;
        this.analyzer = analyzer;
        this.graph = graph;
    }

    /** @throws com.nedkuj.pathwise.agent.DrillsDisabledException if a drill is asked for while drills are off */
    public CoachAnswer ask(UUID profileId, String question, FailureDrill drill) {
        var profile = profiles.get(profileId);
        var facts = new PathFacts(profile, analyzer.analyze(profile), graph);
        var text = question.strip();
        var mentioned = CoachQuestionTask.mentionedIn(text, facts);

        var outcome = llm.ask(new CoachQuestionTask(text, facts, mentioned), drill);
        var reply = switch (outcome) {
            case LlmOutcome.Answered<CoachReply> answered -> answered.value();
            case LlmOutcome.FellBack<CoachReply> fellBack -> FactsCoach.answer(text, facts, mentioned);
        };
        return new CoachAnswer(text, reply.reply(), reply.subject(), reply.notInCatalog(), reply.relevance(),
                reply.related(), outcome.provenance());
    }
}
