package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.items.FishingPlan.Gap;
import io.github.maltenn.skyblockultimate.features.items.FishingPlan.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class FishingPlanTest {
    private static Step step(String id, long speed, long chance, double cost) {
        return new Step(id, null, id, "", speed, chance, cost);
    }

    @Test
    void coverIsNotGreedy() {
        var one = step("one", 6, 6, 5);
        var two = step("two", 4, 4, 4);
        var both = step("both", 10, 10, 10);
        var gap = new Gap(10, 10);
        assertEquals(List.of(two, one), FishingPlan.solve(gap, List.of(List.of(one), List.of(two), List.of(both))).chosen());
        // Six for five is better per coin, but then we still have to buy the whole ten.
        assertEquals(List.of(both), FishingPlan.solve(gap, List.of(List.of(one), List.of(both))).chosen());
        var single = step("single", 10, 10, 8);
        assertEquals(List.of(single), FishingPlan.solve(gap, List.of(List.of(one), List.of(two), List.of(single))).chosen());
        assertEquals(8, FishingPlan.solve(gap, List.of(List.of(one, two), List.of(step("unknown", 10, 10, Double.NaN))))
                .left().missing());
    }

    @Test
    void replacementsCanSpendSurplusButNotTwice() {
        var extra = step("surplus", 5, 0, 2);
        var swap = step("trade", -5, 10, 2);
        var full = step("full", 0, 10, 8);
        assertEquals(4, FishingPlan.solve(new Gap(0, 10), List.of(List.of(extra), List.of(swap, full))).cost());
        assertEquals(2, FishingPlan.solve(new Gap(-5, 10), List.of(List.of(extra), List.of(swap, full))).cost());
    }

    @Test
    void agreesWithExhaustiveSearchIncludingLossesAndTies() {
        var random = new Random(1728);
        for (int trial = 0; trial < 125; trial++) {
            var groups = new ArrayList<List<Step>>();
            for (int i = 0; i < 6; i++) {
                var group = new ArrayList<Step>();
                for (int j = 0; j < 3; j++) group.add(step(i + "/" + j, random.nextInt(81) - 25,
                        random.nextInt(81) - 25, random.nextInt(21)));
                groups.add(group);
            }
            var gap = new Gap(random.nextInt(300) - 30, random.nextInt(300) - 30);
            var result = FishingPlan.solve(gap, groups);
            assertEquals(brute(groups, 0, gap, 0), new Score(result.left().missing(), result.cost()));
            assertEquals(result, FishingPlan.solve(gap, groups));
            assertTrue(result.chosen().size() <= groups.size());
        }
    }

    private record Score(long missing, double cost) {}

    private Score brute(List<List<Step>> groups, int at, Gap gap, double cost) {
        if (at == groups.size()) return new Score(Math.max(0, gap.speed()) + Math.max(0, gap.chance()), cost);
        var best = brute(groups, at + 1, gap, cost);
        for (var step : groups.get(at)) {
            var score = brute(groups, at + 1, new Gap(gap.speed() - step.speed(), gap.chance() - step.chance()), cost + step.cost());
            if (score.missing < best.missing || score.missing == best.missing && score.cost < best.cost) best = score;
        }
        return best;
    }
}
