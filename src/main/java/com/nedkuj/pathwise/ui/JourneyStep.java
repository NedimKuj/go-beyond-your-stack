package com.nedkuj.pathwise.ui;

/** The pages a profile walks through, in order, with the REST resource behind each. */
enum JourneyStep {
    PROFILE("Profile", "Where you stand", "", ""),
    GAPS("Gap analysis", "What is missing", "/gaps", "/gaps"),
    PATH("Learning path", "In what order", "/path", "/path"),
    PROGRESS("Progress", "How far you are", "/progress", "/progress"),
    TODAY("Today", "Before standup", "/today", "/today");

    private final String title;
    private final String tagline;
    private final String pagePath;
    private final String apiPath;

    JourneyStep(String title, String tagline, String pagePath, String apiPath) {
        this.title = title;
        this.tagline = tagline;
        this.pagePath = pagePath;
        this.apiPath = apiPath;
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

    public int number() {
        return ordinal() + 1;
    }
}
