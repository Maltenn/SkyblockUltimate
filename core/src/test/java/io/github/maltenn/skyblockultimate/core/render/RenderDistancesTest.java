package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Far;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Kind;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Seen;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderDistancesTest {
    private static Limits limits(Distances distances) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, distances);
    }

    private static Seen entity(int id, Kind kind, double distance) {
        return new Seen(id, kind, false, "", false, false, true, distance);
    }

    @Test
    void rolesStaySeparate() {
        assertEquals(Far.PLAYER, RenderPlan.far(entity(1, Kind.PLAYER, 50)));
        assertEquals(Far.NONE, RenderPlan.far(new Seen(2, Kind.PLAYER, false, "NPC", false, false, false, 50)));
        assertEquals(Far.MOB, RenderPlan.far(entity(3, Kind.MOB, 50)));
        assertEquals(Far.STAND, RenderPlan.far(entity(4, Kind.ARMOR_STAND, 50)));
        assertEquals(Far.STAND, RenderPlan.far(new Seen(5, Kind.ARMOR_STAND, true, "", false, true, false, 50)));
        for (String name : List.of("shop", "234", "")) {
            assertEquals(Far.NONE, RenderPlan.far(new Seen(6, Kind.ARMOR_STAND, true, name, true, false, false, 50)));
        }
        assertEquals(Far.ITEM, RenderPlan.far(entity(7, Kind.ITEM, 50)));
        assertEquals(Far.FRAME, RenderPlan.far(entity(8, Kind.ITEM_FRAME, 50)));
        assertEquals(Far.NONE, RenderPlan.far(entity(9, Kind.FISHING_HOOK, 50)));
        assertEquals(Far.NONE, RenderPlan.far(entity(10, Kind.OTHER, 50)));
    }

    @Test
    void strictBoundaryAndIdExceptionsInEveryCategory() {
        Limits rules = limits(new Distances(10, 11, 12, 13, 14, Set.of(), Set.of(4)));
        int range = 10;
        for (Kind kind : List.of(Kind.PLAYER, Kind.MOB, Kind.ARMOR_STAND, Kind.ITEM_FRAME, Kind.ITEM)) {
            var entities = List.of(entity(1, kind, range - .01), entity(2, kind, range),
                    entity(3, kind, range + .01), entity(4, kind, 200));
            assertEquals(Set.of(3), RenderPlan.hidden(entities, rules));
            range++;
        }
    }

    @Test
    void namesAreExactAndOldLimitsStillApply() {
        Limits rules = limits(new Distances(16, 0, 0, 0, 16, Set.of(" Alex ", " "), Set.of(6)));
        var entities = List.of(new Seen(1, Kind.PLAYER, false, "alex", false, false, true, 20),
                new Seen(2, Kind.PLAYER, false, "alex2", false, false, true, 20),
                entity(3, Kind.PLAYER, 20), entity(4, Kind.MOB, 200), entity(5, Kind.ITEM, 5),
                entity(6, Kind.ITEM, 25), entity(7, Kind.ITEM, 20));
        assertEquals(Set.of(2, 3, 7), RenderPlan.hidden(entities, rules));
        Limits caps = new Limits(false, 0, 0, List.of(), 0, 1, true, Set.of(), 100);
        assertEquals(Set.of(1, 2, 3, 6, 7), RenderPlan.hidden(entities, RenderLimitRegistry.strictest(caps, rules)));
    }

    @Test
    void mergeUsesNonzeroMinimumAndBothKeepLists() {
        Limits a = limits(new Distances(16, 0, 30, 40, 0, Set.of(" A "), Set.of(1)));
        Limits b = limits(new Distances(32, 10, 0, 25, 0, Set.of("B"), Set.of(2)));
        Limits both = limits(new Distances(16, 10, 30, 25, 0, Set.of("a", "b"), Set.of(1, 2)));
        assertEquals(both, RenderLimitRegistry.strictest(a, b));
        assertEquals(both, RenderLimitRegistry.strictest(b, a));
    }

    @Test
    void immutableAndOptIn() {
        var ids = new HashSet<>(Set.of(1));
        var distances = new Distances(0, 0, 0, 0, 0, Set.of(" "), ids);
        ids.clear();
        assertEquals(Set.of(1), distances.keepIds());
        assertTrue(distances.keepPlayers().isEmpty());
        assertFalse(distances.active());
        assertThrows(IllegalArgumentException.class, () -> new Distances(0, 0, 0, 0, -1, Set.of(), Set.of()));
        assertTrue(Limits.NONE.none());
        for (Limits old : List.of(
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE))) {
            assertEquals(Distances.NONE, old.distances());
        }
    }
}
