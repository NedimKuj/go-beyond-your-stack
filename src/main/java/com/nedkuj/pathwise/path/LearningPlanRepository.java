package com.nedkuj.pathwise.path;

import java.util.Optional;
import java.util.UUID;

public interface LearningPlanRepository {

    LearningPlan save(LearningPlan plan);

    Optional<LearningPlan> findByProfileId(UUID profileId);
}
