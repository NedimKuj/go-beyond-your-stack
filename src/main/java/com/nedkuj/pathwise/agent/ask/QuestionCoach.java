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
 * the catalog doesn't have; when it can't answer, the facts answer alone. The last few questions go
 * along, so a follow-up such as "and after that?" is read in context, and every answer is kept in
 * the profile's {@link CoachConversation}.
 */
@Service
public class QuestionCoach {

    /** How many earlier questions go along with a new one, so follow-ups make sense without a long prompt. */
    private static final int CONTEXT_EXCHANGES = 3;

    private final LlmGateway llm;
    private final ProfileService profiles;
    private final GapAnalyzer analyzer;
    private final SkillGraph graph;
    private final CoachConversation conversation;

    QuestionCoach(
            LlmGateway llm, ProfileService profiles, GapAnalyzer analyzer, SkillGraph graph,
            CoachConversation conversation) {
        this.llm = llm;
        this.profiles = profiles;
        this.analyzer = analyzer;
        this.graph = graph;
        this.conversation = conversation;
    }

    /** @throws com.nedkuj.pathwise.agent.DrillsDisabledException if a drill is asked for while drills are off */
    public CoachAnswer ask(UUID profileId, String question, FailureDrill drill) {
        var profile = profiles.get(profileId);
        var facts = new PathFacts(profile, analyzer.analyze(profile), graph);
        var text = question.strip();
        var mentioned = CoachQuestionTask.mentionedIn(text, facts);

        var earlier = conversation.history(profileId).stream()
                .limit(CONTEXT_EXCHANGES)
                .map(answer -> new Exchange(answer.question(), answer.reply()))
                .toList()
                .reversed();

        var outcome = llm.ask(new CoachQuestionTask(text, facts, mentioned, earlier), drill);
        var reply = switch (outcome) {
            case LlmOutcome.Answered<CoachReply> answered -> answered.value();
            case LlmOutcome.FellBack<CoachReply> fellBack -> FactsCoach.answer(text, facts, mentioned);
        };
        var answer = new CoachAnswer(text, reply.reply(), reply.subject(), reply.notInCatalog(), reply.relevance(),
                reply.related(), outcome.provenance());
        conversation.add(profileId, answer);
        return answer;
    }
}
