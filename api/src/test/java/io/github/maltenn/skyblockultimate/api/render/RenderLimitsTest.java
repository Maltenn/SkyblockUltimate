package io.github.maltenn.skyblockultimate.api.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clutter;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Dying;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ParticleRules;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderLimitsTest {
    @Test
    void oldConstructorsLeaveDeathsAndClutterAlone() {
        for (Limits limits : List.of(
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE, OtherHooks.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE, OtherHooks.NONE,
                        Distances.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE, OtherHooks.NONE,
                        Distances.NONE, ParticleRules.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE))) {
            assertEquals(Clutter.NONE, limits.clutter());
            assertEquals(Dying.NONE, limits.dying());
        }
        assertTrue(Limits.NONE.none());
        assertFalse(Clutter.NONE.active());
        assertEquals(0, new RenderLimits.Stats(0, 0, 0, 0, 0, 0, false, 0, 0, 0, false, 5).clutterHidden());
        assertEquals(0, new RenderLimits.Stats(0, 0, 0, 0, 0, 0, false, 0, 0, 0, false).dyingHidden());
    }

    @Test
    void copiesExceptionsAndOnlyBodyOrTagFlagsActivate() {
        var ids = new HashSet<>(Set.of(5));
        var rule = new Dying(false, false, true, ids);
        ids.clear();
        assertEquals(Set.of(5), rule.keepIds());
        assertFalse(rule.active());
        assertTrue(new Dying(true, false, false, ids).active());
        assertTrue(new Dying(false, true, false, ids).active());
    }
}
