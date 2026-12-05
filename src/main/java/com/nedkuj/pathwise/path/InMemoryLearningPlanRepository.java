package com.nedkuj.pathwise.path;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
class InMemoryLearningPlanRepository implements LearningPlanRepository {

    private final Map<UUID, LearningPlan> plans = new ConcurrentHashMap<>();

    @Override
    public LearningPlan save(LearningPlan plan) {
        plans.put(plan.profileId(), plan);
        return plan;
    }

    @Override
    public Optional<LearningPlan> findByProfileId(UUID profileId) {
        return Optional.ofNullable(plans.get(profileId));
    }
}
