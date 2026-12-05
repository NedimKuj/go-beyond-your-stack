package com.nedkuj.pathwise.ui;

import java.util.List;

/** The pages a profile walks through, in order, with the REST resource behind each. */
enum JourneyStep {
    PROFILE("Profile", "Where you stand", "", "", "What does my goal need most?"),
    GAPS("Gap analysis", "What is missing", "/gaps", "/gaps", "What's missing and why?"),
    PATH("Learning path", "In what order", "/path", "/path", "What could I leave out?"),
    PROGRESS("Progress", "How far you are", "/progress", "/progress", "What's left to learn?"),
    TODAY("Today", "Before standup", "/today", "/today", "What's left to learn?");

    /** A skill outside the catalog, to show the coach says so and still judges it. */
    private static final String OUTSIDE_THE_CATALOG = "What about Kafka?";

    private final String title;
    private final String tagline;
    private final String pagePath;
    private final String apiPath;
    private final String question;

    JourneyStep(String title, String tagline, String pagePath, String apiPath, String question) {
        this.title = title;
        this.tagline = tagline;
        this.pagePath = pagePath;
        this.apiPath = apiPath;
        this.question = question;
    }

    public String title() {
        return title;
    }

    public String tagline() {
        return tagline;
    }

    /** Page path relative to {@code /profiles/{id}}. */
    public String pagePath() {
        return pagePath;
    }

    /** REST resource relative to {@code /api/profiles/{id}} that holds the same data as JSON. */
    public String apiPath() {
        return apiPath;
    }

    /** Questions the coach card offers on this step, to show what it can answer. */
    public List<String> questions() {
        return List.of(question, OUTSIDE_THE_CATALOG);
    }

    public int number() {
        return ordinal() + 1;
    }
}
