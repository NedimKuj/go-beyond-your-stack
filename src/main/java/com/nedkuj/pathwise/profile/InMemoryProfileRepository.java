package com.nedkuj.pathwise.profile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
class InMemoryProfileRepository implements ProfileRepository {

    private final Map<UUID, Profile> profiles = new ConcurrentHashMap<>();

    @Override
    public Profile save(Profile profile) {
        profiles.put(profile.id(), profile);
        return profile;
    }

    @Override
    public Optional<Profile> findById(UUID id) {
        return Optional.ofNullable(profiles.get(id));
    }

    @Override
    public List<Profile> findAll() {
        var all = new ArrayList<>(profiles.values());
        all.sort(Comparator.comparing(Profile::name, String.CASE_INSENSITIVE_ORDER));
        return all;
    }
}
