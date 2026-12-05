package com.nedkuj.pathwise.agent.bite;

import java.util.List;

/**
 * The LLM's plan for today's session, before any checks.
 *
 * @param goal one sentence on what the person will have by the end
 * @param steps the session's parts, with minutes each
 * @param doneWhen an outcome the person can check themselves, such as a program that runs
 */
record LlmBiteAnswer(String goal, List<BitePlanStep> steps, String doneWhen) {
}
