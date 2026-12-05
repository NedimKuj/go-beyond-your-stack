package com.nedkuj.pathwise.profile;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface ProfileRepository extends ListCrudRepository<Profile, UUID> {

    List<Profile> findAllByOrderByName();
}
