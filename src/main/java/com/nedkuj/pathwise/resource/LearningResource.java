package com.nedkuj.pathwise.resource;

import java.net.URI;

/**
 * A place to learn a skill.
 *
 * @param url a stable https address, checked by hand when it went into the catalog
 * @param free whether it can be read or taken without paying
 */
public record LearningResource(String title, String provider, URI url, ResourceKind kind, boolean free) {

    /** The host name without {@code www.}, to show next to the link. */
    public String host() {
        var host = url.getHost();
        return host.startsWith("www.") ? host.substring(4) : host;
    }
}
