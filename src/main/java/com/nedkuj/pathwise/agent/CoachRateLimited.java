package com.nedkuj.pathwise.agent;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler method that puts a question to the AI coach, so each profile may call it only
 * {@code pathwise.agent.requests-per-minute} times a minute. The profile comes from the
 * {@code profileId} or {@code id} path variable; a handler without one is limited by client address.
 *
 * @see CoachRateLimiter
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface CoachRateLimited {
}
