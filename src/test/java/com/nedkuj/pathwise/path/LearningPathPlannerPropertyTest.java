package com.nedkuj.pathwise.path;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.gap.GapReason;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Properties of {@link LearningPathPlanner#arrange} that must hold for any prerequisite graph, not
 * just the catalog's. Each case is a random acyclic graph of up to 12 steps in any input order, with
 * some prerequisites already done, and a random wish list that may repeat or name unknown ids. Cases
 * come from fixed seeds, so a failure names the seed that reproduces it.
 */
class LearningPathPlannerPropertyTest {

    private static final int CASES = 300;
    /** Ids at or above this are prerequisites the person has already done, so they are not steps. */
    private static final int DONE_IDS = 1000;

    private final LearningPathPlanner planner = new LearningPathPlanner();

    @ParameterizedTest
    @MethodSource("graphs")
    void keepsEveryStepExactlyOnce(Graph graph) {
        var arranged = planner.arrange(graph.steps(), graph.wishes());

        assertThat(arranged).containsExactlyInAnyOrderElementsOf(graph.steps());
    }

    @ParameterizedTest
    @MethodSource("graphs")
    void putsEveryPrerequisiteStillToDoBeforeTheStepThatNeedsIt(Graph graph) {
        var arranged = planner.arrange(graph.steps(), graph.wishes());

        var position = positions(arranged);
        for (var step : arranged) {
            for (var prerequisite : step.prerequisites()) {
                if (position.containsKey(prerequisite.id())) {
                    assertThat(position.get(prerequisite.id()))
                            .as("%s before %s", prerequisite.name(), step.skill().name())
                            .isLessThan(position.get(step.skill().id()));
                }
            }
        }
    }

    @ParameterizedTest
    @MethodSource("graphs")
    void passesItsOwnCheck(Graph graph) {
        var arranged = planner.arrange(graph.steps(), graph.wishes());

        assertThat(planner.problemsWith(graph.steps(), ids(arranged))).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("graphs")
    void keepsAnOrderThatAlreadyRespectsPrerequisites(Graph graph) {
        var valid = ids(planner.arrange(graph.steps(), graph.wishes()));

        assertThat(ids(planner.arrange(graph.steps(), valid))).isEqualTo(valid);
    }

    @ParameterizedTest
    @MethodSource("graphs")
    void bringsOnlyWhatAWishedStepNeedsAlongJustAheadOfIt(Graph graph) {
        var wished = graph.steps().get(graph.pick() % graph.steps().size());

        var arranged = ids(planner.arrange(graph.steps(), List.of(wished.skill().id())));

        var needed = prerequisitesToDo(wished, graph.steps());
        int wishedAt = arranged.indexOf(wished.skill().id());
        assertThat(wishedAt).isEqualTo(needed.size());
        assertThat(arranged.subList(0, wishedAt)).containsExactlyInAnyOrderElementsOf(needed);
    }

    @ParameterizedTest
    @MethodSource("graphs")
    void catchesAStepMovedAheadOfAPrerequisite(Graph graph) {
        var withPrerequisite = graph.steps().stream()
                .filter(step -> step.prerequisites().stream().anyMatch(prerequisite -> prerequisite.id() < DONE_IDS))
                .toList();
        if (withPrerequisite.isEmpty()) {
            return;
        }
        var step = withPrerequisite.get(graph.pick() % withPrerequisite.size());
        var order = new ArrayList<>(ids(planner.arrange(graph.steps(), List.of())));
        order.remove(Integer.valueOf(step.skill().id()));
        order.addFirst(step.skill().id());

        assertThat(planner.problemsWith(graph.steps(), order))
                .anySatisfy(problem -> assertThat(problem).startsWith(step.skill().name() + " comes before"));
    }

    static Stream<Graph> graphs() {
        return LongStream.range(0, CASES).mapToObj(Graph::random);
    }

    /**
     * One random case.
     *
     * @param pick a random non-negative number, for properties that choose one step
     */
    record Graph(long seed, List<PathStep> steps, List<Integer> wishes, int pick) {

        /** Step {@code n} may only need steps made before it, or skills already done, so the graph is acyclic. */
        static Graph random(long seed) {
            var random = new Random(seed);
            int size = 1 + random.nextInt(12);
            var steps = new ArrayList<PathStep>(size);
            for (int id = 1; id <= size; id++) {
                Set<Integer> prerequisites = new HashSet<>();
                int count = random.nextInt(4);
                for (int i = 0; i < count; i++) {
                    prerequisites.add(id > 1 && random.nextInt(5) > 0
                            ? 1 + random.nextInt(id - 1)
                            : DONE_IDS + random.nextInt(10));
                }
                steps.add(step(id, prerequisites));
            }
            Collections.shuffle(steps, random);

            var wishes = new ArrayList<Integer>();
            int wishCount = random.nextInt(7);
            for (int i = 0; i < wishCount; i++) {
                wishes.add(random.nextInt(5) > 0 ? 1 + random.nextInt(size) : 13 + random.nextInt(2000));
            }
            return new Graph(seed, List.copyOf(steps), List.copyOf(wishes), random.nextInt(Integer.MAX_VALUE));
        }

        @Override
        public String toString() {
            return "seed " + seed;
        }
    }

    private static PathStep step(int id, Set<Integer> prerequisites) {
        return new PathStep(new SkillRef(id, "S" + id), Level.NONE, Level.BEGINNER, GapReason.GOAL, 10,
                prerequisites.stream().sorted().map(p -> new Prerequisite(p, "S" + p)).toList(),
                StepStatus.TODO, null, null);
    }

    private static Set<Integer> prerequisitesToDo(PathStep step, List<PathStep> steps) {
        Map<Integer, PathStep> byId = new HashMap<>();
        steps.forEach(each -> byId.put(each.skill().id(), each));
        Set<Integer> needed = new HashSet<>();
        var queue = new ArrayList<>(step.prerequisites());
        while (!queue.isEmpty()) {
            var next = byId.get(queue.removeLast().id());
            if (next != null && needed.add(next.skill().id())) {
                queue.addAll(next.prerequisites());
            }
        }
        return needed;
    }

    private static Map<Integer, Integer> positions(List<PathStep> steps) {
        Map<Integer, Integer> position = new HashMap<>();
        for (int i = 0; i < steps.size(); i++) {
            position.put(steps.get(i).skill().id(), i);
        }
        return position;
    }

    private static List<Integer> ids(List<PathStep> steps) {
        return steps.stream().map(step -> step.skill().id()).toList();
    }
}
