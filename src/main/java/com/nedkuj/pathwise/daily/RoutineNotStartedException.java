package com.nedkuj.pathwise.daily;

import java.util.UUID;

public class RoutineNotStartedException extends RuntimeException {

    public RoutineNotStartedException(UUID profileId) {
        super("Profile %s has no daily routine yet; set one with PUT /api/profiles/%s/routine"
                .formatted(profileId, profileId));
    }
}
