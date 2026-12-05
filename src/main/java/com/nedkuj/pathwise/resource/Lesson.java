package com.nedkuj.pathwise.resource;

import java.net.URI;

/**
 * One entry of a skill's lesson plan: a specific chapter or guide, and what to do with it.
 *
 * @param url the chapter itself, not the course's front page; checked by hand when it was added
 * @param minutes how long the chapter takes, task included; projects have none and fill the time
 *     the step has left
 * @param task the concrete thing to do once the chapter is read
 * @param basics whether a related skill you already know covers it, so a head start skips it
 */
public record Lesson(String title, URI url, int minutes, String task, LessonKind kind, boolean basics) {

    /** The host name without {@code www.}, to show next to the link. */
    public String host() {
        var host = url.getHost();
        return host.startsWith("www.") ? host.substring(4) : host;
    }
}
