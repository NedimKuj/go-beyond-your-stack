package com.nedkuj.pathwise.daily;

import java.util.UUID;
import org.springframework.data.relational.core.mapping.event.BeforeConvertCallback;
import org.springframework.stereotype.Component;

/** Gives a new routine its id just before the first insert. */
@Component
class DailyRoutineIdAssigner implements BeforeConvertCallback<DailyRoutine> {

    @Override
    public DailyRoutine onBeforeConvert(DailyRoutine routine) {
        return routine.id() == null ? routine.withId(UUID.randomUUID()) : routine;
    }
}
