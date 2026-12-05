package com.nedkuj.pathwise.profile;

/**
 * Published after a profile is created or changed, so anything derived from it can catch up.
 *
 * @param cause a short, human-readable reason, shown to the person when their path changes
 */
public record ProfileChangedEvent(Profile profile, String cause) {
}
