package io.github.maltenn.skyblockultimate.api.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clutter;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Dying;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Fire;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ParticleRules;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.StatusIcons;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderLimitsTest {
    @Test
    void statusIconRulesNormalizeIdsAndRequireSomethingToHide() {
        assertFalse(StatusIcons.NONE.active());
        assertFalse(new StatusIcons(0, true, Set.of(), Set.of("speed"), true).active());
        assertTrue(new StatusIcons(1, false, Set.of(), Set.of(), false).active());
        var rule = new StatusIcons(0, false, Set.of(" SPEED "), Set.of(" Mod:Jump "), false);
        assertTrue(rule.active());
        assertEquals(Set.of("minecraft:speed"), rule.hide());
        assertEquals(Set.of("mod:jump"), rule.keep());
        assertThrows(IllegalArgumentException.class, () -> new StatusIcons(-1, false, Set.of(), Set.of(), false));
        assertThrows(IllegalArgumentException.class, () -> new StatusIcons(0, false, Set.of(" "), Set.of(), false));
    }

    @Test
    void firePercentagesIncludeBothEndpoints() {
        assertFalse(Fire.NONE.active());
        assertTrue(new Fire(false, 100, 100).active());
        assertTrue(new Fire(false, 0, 0).active());
        assertTrue(new Fire(true, 0, 100).active());
        for (int invalid : List.of(-1, 101)) {
            assertThrows(IllegalArgumentException.class, () -> new Fire(false, invalid, 50));
            assertThrows(IllegalArgumentException.class, () -> new Fire(false, 50, invalid));
        }
    }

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
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, Clutter.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                        Clutter.NONE, Fire.NONE))) {
            assertEquals(StatusIcons.NONE, limits.statusIcons());
            assertEquals(Fire.NONE, limits.fire());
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
