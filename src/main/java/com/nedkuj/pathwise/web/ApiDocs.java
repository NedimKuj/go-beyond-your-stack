package com.nedkuj.pathwise.web;

/**
 * Text the API catalog shares between controllers: the names of the groups it sorts endpoints
 * into, and help for parameters that many endpoints take.
 */
public final class ApiDocs {

    public static final String PROFILES = "Profiles";
    public static final String SKILL_GRAPH = "Skill graph";
    public static final String GAPS = "Gaps";
    public static final String LEARNING_PATH = "Learning path";
    public static final String RESOURCES = "Where to learn";
    public static final String DAILY = "Daily routine";
    public static final String COACH = "AI coach";
    public static final String COACH_HEALTH = "AI coach health";

    /** Help for the {@code drill} query parameter of every AI coach endpoint. */
    public static final String DRILL =
            "Demo only: simulates an AI coach failure, such as TIMEOUT, to show the fallback. Needs drills turned on.";

    /** A whole profile body: a Kotlin Android developer heading for Java backend work. */
    public static final String SAMPLE_PROFILE = """
            {
              "name": "Sam",
              "yearsOfExperience": 5,
              "skills": [
                { "skillId": 124, "level": "ADVANCED", "years": 5 },
                { "skillId": 110, "level": "ADVANCED", "years": 5 },
                { "skillId": 233, "level": "INTERMEDIATE", "years": 5 },
                { "skillId": 56, "level": "BEGINNER", "years": 1 }
              ],
              "goal": { "type": "ROLE", "roleId": "java-backend" },
              "hoursPerWeek": 8
            }
            """;

    private ApiDocs() {
    }
}
