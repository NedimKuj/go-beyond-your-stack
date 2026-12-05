package com.nedkuj.pathwise.daily;

import com.nedkuj.pathwise.resource.LessonKind;
import java.net.URI;

/**
 * What to do in one daily session: one specific page and one concrete task.
 *
 * @param url the page to open, or {@code null} when the catalog has nothing for the skill
 * @param source the site the page is on, or {@code null} with no page
 * @param task what to do before the session ends
 * @param number which lesson or project of the step this is, counted from 1
 * @param of how many lessons and projects the step has
 * @param part which session of this lesson or project, counted from 1
 * @param parts how many sessions this lesson or project takes at the routine's minutes a day
 */
public record BiteActivity(
        String title, URI url, String source, String task, LessonKind kind, int number, int of, int part, int parts) {
}
