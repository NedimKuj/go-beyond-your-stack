package com.nedkuj.pathwise.agent.ask;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.Provenance;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class CoachConversationTest {

    private final CoachConversation conversation = new CoachConversation();

    @Test
    void keepsTheLastAnswersOfEachProfileNewestFirst() {
        var ana = UUID.randomUUID();
        var ben = UUID.randomUUID();
        IntStream.rangeClosed(1, CoachConversation.KEPT_PER_PROFILE + 2)
                .forEach(n -> conversation.add(ana, answer("Question " + n)));
        conversation.add(ben, answer("Ben's question"));

        assertThat(conversation.history(ana)).extracting(CoachAnswer::question)
                .hasSize(CoachConversation.KEPT_PER_PROFILE)
                .startsWith("Question 12", "Question 11")
                .endsWith("Question 3");
        assertThat(conversation.history(ben)).extracting(CoachAnswer::question).containsExactly("Ben's question");
        assertThat(conversation.history(UUID.randomUUID())).isEmpty();
    }

    private static CoachAnswer answer(String question) {
        return new CoachAnswer(question, "Reply", null, null, Relevance.OPEN, List.of(), Provenance.rulesOnly());
    }
}
