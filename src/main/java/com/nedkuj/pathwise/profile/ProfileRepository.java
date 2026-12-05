package com.nedkuj.pathwise.profile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Storage for profiles, shaped like a Spring Data repository so a database can replace it. */
public interface ProfileRepository {

    Profile save(Profile profile);

    Optional<Profile> findById(UUID id);

    List<Profile> findAll();
}
