package com.nedkuj.pathwise.agent;

import java.util.List;

/** Skills chosen for a goal by either the LLM or the fallback, already checked against the graph. */
record SkillSelection(String summary, List<SuggestedSkill> skills, List<String> notices) {

    SkillSelection {
        skills = List.copyOf(skills);
        notices = List.copyOf(notices);
    }
}
