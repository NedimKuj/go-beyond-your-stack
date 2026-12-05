package com.nedkuj.pathwise.profile;

import java.util.UUID;

public class ProfileNotFoundException extends RuntimeException {

    public ProfileNotFoundException(UUID id) {
        super("No profile with id " + id);
    }
}
