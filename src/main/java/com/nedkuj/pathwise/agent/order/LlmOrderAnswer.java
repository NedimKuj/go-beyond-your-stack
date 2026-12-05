package com.nedkuj.pathwise.agent.order;

import java.util.List;

/**
 * The LLM's answer to a push-back on the step order, before any checks.
 *
 * @param order every remaining step's skill id, in the order the model proposes
 * @param reply what the model says to the person
 */
record LlmOrderAnswer(List<Integer> order, String reply) {
}
