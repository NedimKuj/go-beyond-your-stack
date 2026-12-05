package com.nedkuj.pathwise.persistence;

import com.nedkuj.pathwise.gap.HeadStart;
import com.nedkuj.pathwise.goal.Goal;
import com.nedkuj.pathwise.path.PathChange;
import com.nedkuj.pathwise.path.StepOrder;
import com.nedkuj.pathwise.profile.GoalAdjustments;
import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.convert.WritingConverter;
import org.springframework.data.jdbc.repository.config.AbstractJdbcConfiguration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spring Data JDBC setup. Values that are small, nested and always read whole (a goal, its hand-made
 * adjustments, the last path change, a step's head start, the chosen step order) go into JSON columns rather than tables of their own.
 */
@Configuration(proxyBeanMethods = false)
class JdbcConfiguration extends AbstractJdbcConfiguration {

    private final JsonMapper json;

    JdbcConfiguration(JsonMapper json) {
        this.json = json;
    }

    @Override
    protected List<?> userConverters() {
        return List.of(
                new GoalWriter(json), new GoalReader(json),
                new AdjustmentsWriter(json), new AdjustmentsReader(json),
                new PathChangeWriter(json), new PathChangeReader(json),
                new HeadStartWriter(json), new HeadStartReader(json),
                new StepOrderWriter(json), new StepOrderReader(json));
    }

    @WritingConverter
    record GoalWriter(JsonMapper json) implements Converter<Goal, String> {
        @Override
        public String convert(Goal goal) {
            return json.writerFor(Goal.class).writeValueAsString(goal);
        }
    }

    @ReadingConverter
    record GoalReader(JsonMapper json) implements Converter<String, Goal> {
        @Override
        public Goal convert(String value) {
            return json.readValue(value, Goal.class);
        }
    }

    @WritingConverter
    record AdjustmentsWriter(JsonMapper json) implements Converter<GoalAdjustments, String> {
        @Override
        public String convert(GoalAdjustments adjustments) {
            return json.writeValueAsString(adjustments);
        }
    }

    @ReadingConverter
    record AdjustmentsReader(JsonMapper json) implements Converter<String, GoalAdjustments> {
        @Override
        public GoalAdjustments convert(String value) {
            return json.readValue(value, GoalAdjustments.class);
        }
    }

    @WritingConverter
    record PathChangeWriter(JsonMapper json) implements Converter<PathChange, String> {
        @Override
        public String convert(PathChange change) {
            return json.writeValueAsString(change);
        }
    }

    @ReadingConverter
    record PathChangeReader(JsonMapper json) implements Converter<String, PathChange> {
        @Override
        public PathChange convert(String value) {
            return json.readValue(value, PathChange.class);
        }
    }

    @WritingConverter
    record HeadStartWriter(JsonMapper json) implements Converter<HeadStart, String> {
        @Override
        public String convert(HeadStart headStart) {
            return json.writeValueAsString(headStart);
        }
    }

    @ReadingConverter
    record HeadStartReader(JsonMapper json) implements Converter<String, HeadStart> {
        @Override
        public HeadStart convert(String value) {
            return json.readValue(value, HeadStart.class);
        }
    }

    @WritingConverter
    record StepOrderWriter(JsonMapper json) implements Converter<StepOrder, String> {
        @Override
        public String convert(StepOrder order) {
            return json.writeValueAsString(order);
        }
    }

    @ReadingConverter
    record StepOrderReader(JsonMapper json) implements Converter<String, StepOrder> {
        @Override
        public StepOrder convert(String value) {
            return json.readValue(value, StepOrder.class);
        }
    }
}
