package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Kind;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Seen;
import io.github.maltenn.skyblockultimate.features.performance.DistancePlan.Options;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DistancePlanTest {
    @Test
    void onlyRequestedFieldsAreSet() {
        Options options = new Options(33, 40, 32, 24, 16, 0, "Shop");
        var plan = DistancePlan.build(options, IslandRules.forIsland("hub", "busy"), Set.of(4), Set.of("sam"));
        var distances = new Distances(33, 40, 32, 24, 16, Set.of("sam"), Set.of(4));
        assertEquals(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, distances), plan);
        var entities = List.of(new Seen(1, Kind.PLAYER, false, "far", false, false, true, 56),
                new Seen(2, Kind.PLAYER, false, "near", false, false, true, 10),
                new Seen(3, Kind.PLAYER, false, "sam", false, false, true, 56),
                new Seen(4, Kind.MOB, false, "", false, false, false, 45),
                new Seen(5, Kind.PLAYER, false, "npc", false, false, false, 56),
                new Seen(6, Kind.MOB, false, "", false, false, false, 45));
        assertEquals(Set.of(1, 6), RenderPlan.hidden(entities, plan));
        assertEquals(new Distances(0, 0, 32, 0, 16, Set.of(), Set.of()),
                DistancePlan.build(options, IslandRules.forIsland("dungeon", "everywhere"),
                        Set.of(), Set.of("sam")).distances());
    }

    @Test
    void minimumAndIndependentTags() {
        for (int n = 1; n < 8; n++) {
            Options options = new Options(n, n, n, n, n, n, " Shop, ,");
            var plan = DistancePlan.build(options, IslandRules.forIsland("hub", "busy"), Set.of(), Set.of());
            assertEquals(new Distances(8, 8, 8, 8, 8, Set.of(), Set.of()), plan.distances());
            assertEquals(8, plan.nameTagDistance());
            assertEquals(List.of("✯", "\uE01A", "☠", "slayer boss", "slayer miniboss", "spawned by",
                    "shop"), plan.keepNames());
            assertEquals(Limits.NONE, DistancePlan.build(options, IslandRules.OFF, Set.of(), Set.of()));
        }
        var tags = DistancePlan.build(new Options(0, 0, 0, 0, 0, 25, ""), IslandRules.forIsland("hub", "busy"),
                Set.of(), Set.of("sam"));
        assertEquals(Distances.NONE, tags.distances());
        assertEquals(25, tags.nameTagDistance());
        var labels = List.of("✯ Archer", "☠ Boss", "Spawned by: Sam", "Shop",
                "Sam's SLAYER BOSS", "SLAYER MINIBOSS");
        var seen = new java.util.ArrayList<Seen>();
        for (int i = 0; i < labels.size(); i++) {
            seen.add(new Seen(i, Kind.ARMOR_STAND, true, labels.get(i), true, false, false, 26));
        }
        assertEquals(Set.of(3), RenderPlan.hidden(seen, tags));
    }
}
