package com.nedkuj.pathwise.daily;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface DailyRoutineRepository extends ListCrudRepository<DailyRoutine, UUID> {

    Optional<DailyRoutine> findByProfileId(UUID profileId);
}
