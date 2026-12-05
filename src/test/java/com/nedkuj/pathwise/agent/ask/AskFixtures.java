package com.nedkuj.pathwise.agent.ask;

import static com.nedkuj.pathwise.support.Profiles.experiencedProfile;
import static com.nedkuj.pathwise.support.TestCatalog.GIT;
import static com.nedkuj.pathwise.support.TestCatalog.GOALS;
import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.HEAD_STARTS;
import static com.nedkuj.pathwise.support.TestCatalog.KOTLIN;

import com.nedkuj.pathwise.gap.EffortEstimator;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.profile.SkillLevel;
import com.nedkuj.pathwise.skill.Level;

/** A Kotlin developer heading for the Java backend role, and the facts the coach answers from. */
final class AskFixtures {

    static final GapAnalyzer ANALYZER = new GapAnalyzer(GRAPH, GOALS, new EffortEstimator(), HEAD_STARTS);

    static final Profile KOTLIN_DEVELOPER = experiencedProfile(5, new RoleGoal("java-backend"),
            new SkillLevel(KOTLIN, Level.ADVANCED, 5), new SkillLevel(GIT, Level.INTERMEDIATE, 5));

    static final PathFacts FACTS = factsFor(KOTLIN_DEVELOPER);

    private AskFixtures() {
    }

    static PathFacts factsFor(Profile profile) {
        return new PathFacts(profile, ANALYZER.analyze(profile), GRAPH);
    }

    static CoachQuestionTask task(String question) {
        return new CoachQuestionTask(question, FACTS, CoachQuestionTask.mentionedIn(question, FACTS));
    }
}
