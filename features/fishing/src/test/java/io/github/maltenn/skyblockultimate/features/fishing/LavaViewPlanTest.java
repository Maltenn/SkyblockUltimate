package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Lava;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.features.fishing.RodKind.Kind;
import java.util.List;
import org.junit.jupiter.api.Test;

class LavaViewPlanTest {
    private static final Lava LOOK = new Lava(true, 35, "red", true);
    private static final String ISLE = Islands.id("crimson_isle");
    private static final String HOLLOWS = Islands.id("crystal_hollows");

    @Test
    void islandScopeAndFogOnly() {
        for (String mode : List.of("hub", "mining_3", "kuudra", "foraging_3")) {
            assertEquals(Lava.NONE, LavaViewPlan.OFF.next(0, Islands.id(mode), "island", Kind.LAVA_ROD, "lava", LOOK).lava());
        }
        for (String id : List.of(ISLE, HOLLOWS, Islands.id("foraging_2"), Islands.id("dynamic"))) {
            var fog = new Lava(false, 60, "blue", true);
            assertEquals(fog, LavaViewPlan.OFF.next(0, id, "island", Kind.NONE, "", fog).lava());
        }
    }

    @Test
    void signalsAndLinger() {
        var idle = LavaViewPlan.OFF.next(0, ISLE, "rod", Kind.ROD, "water", LOOK);
        assertEquals(Lava.NONE, idle.lava());
        assertEquals(LOOK, idle.next(1, ISLE, "rod", Kind.ROD, "lava", LOOK).lava());
        var cast = idle.next(1, ISLE, "rod", Kind.LAVA_ROD, "", LOOK);
        assertEquals(LOOK, cast.lava());
        var swap = cast.next(60_000, ISLE, "rod", Kind.WEAPON, "", LOOK);
        assertEquals(LOOK, swap.lava());
        var later = swap.next(89_999, ISLE, "rod", Kind.WEAPON, "", LOOK);
        assertEquals(LOOK, later.lava());
        assertEquals(Lava.NONE, later.next(90_000, ISLE, "rod", Kind.WEAPON, "", LOOK).lava());
        assertEquals(Lava.NONE, swap.next(61_000, HOLLOWS, "rod", Kind.NONE, "", LOOK).lava());
    }
}
