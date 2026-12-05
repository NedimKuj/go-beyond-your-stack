package com.nedkuj.pathwise.path;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface LearningPlanRepository extends ListCrudRepository<LearningPlan, UUID> {

    Optional<LearningPlan> findByProfileId(UUID profileId);
}
