package com.nedkuj.pathwise.path;

import java.util.UUID;
import org.springframework.data.relational.core.mapping.event.BeforeConvertCallback;
import org.springframework.stereotype.Component;

/** Gives a new plan its id just before the first insert. */
@Component
class LearningPlanIdAssigner implements BeforeConvertCallback<LearningPlan> {

    @Override
    public LearningPlan onBeforeConvert(LearningPlan plan) {
        return plan.id() == null ? plan.withId(UUID.randomUUID()) : plan;
    }
}
