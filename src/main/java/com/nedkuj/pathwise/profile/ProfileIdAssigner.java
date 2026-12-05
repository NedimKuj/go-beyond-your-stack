package com.nedkuj.pathwise.profile;

import java.util.UUID;
import org.springframework.data.relational.core.mapping.event.BeforeConvertCallback;
import org.springframework.stereotype.Component;

/** Gives a new profile its id just before the first insert. */
@Component
class ProfileIdAssigner implements BeforeConvertCallback<Profile> {

    @Override
    public Profile onBeforeConvert(Profile profile) {
        return profile.id() == null ? profile.withId(UUID.randomUUID()) : profile;
    }
}
