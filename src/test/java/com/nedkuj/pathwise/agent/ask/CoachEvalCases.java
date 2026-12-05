package com.nedkuj.pathwise.agent.ask;

import static com.nedkuj.pathwise.support.TestCatalog.DOCKER;

import com.nedkuj.pathwise.agent.eval.EvalCase;
import java.util.List;

/** Eval cases for the coach's answers to free-text questions. */
public final class CoachEvalCases {

    private CoachEvalCases() {
    }

    public static List<EvalCase<?>> cases() {
        return List.of(
                EvalCase.of("a skill outside the catalog: What about Kafka?",
                        AskFixtures.task("What about Kafka?"),
                        "says Kafka is not in the catalog and does not call it needed",
                        reply -> "Kafka".equalsIgnoreCase(reply.notInCatalog())
                                && reply.subject() == null
                                && reply.relevance() != Relevance.NEEDED,
                        """
                        {"reply": "Kafka is not in Pathwise's catalog, so your path can't include it. It is a common \
                        message broker in Java backends, and Spring Boot has good support for it, so it is useful once \
                        the core is in place.",
                         "skillId": null, "otherSkill": "Kafka", "relevance": "USEFUL", "relatedSkillIds": [80, 71]}
                        """),
                EvalCase.of("a goal skill: Do I really need Docker?",
                        AskFixtures.task("Do I really need Docker?"),
                        "calls Docker needed, as the facts say",
                        reply -> reply.subject() != null
                                && reply.subject().skill().id() == DOCKER
                                && reply.relevance() == Relevance.NEEDED,
                        """
                        {"reply": "Yes. The Java backend role asks for Docker, so it is on your path: services are \
                        shipped as containers.",
                         "skillId": 13, "otherSkill": "", "relevance": "NEEDED", "relatedSkillIds": []}
                        """));
    }
}
