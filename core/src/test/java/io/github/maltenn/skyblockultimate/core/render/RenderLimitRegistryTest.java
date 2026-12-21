package io.github.maltenn.skyblockultimate.core.render;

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
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderLimitRegistryTest {
    private static Limits clutter(Clutter rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE,
                OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, rule);
    }

    @Test
    void combinesEachClutterFlagIndependently() {
        var a = clutter(new Clutter(true, false, true, false));
        var b = clutter(new Clutter(false, true, false, true));
        assertEquals(a, RenderLimitRegistry.strictest(a, Limits.NONE));
        assertEquals(b, RenderLimitRegistry.strictest(Limits.NONE, b));
        assertEquals(new Clutter(true, true, true, true), RenderLimitRegistry.strictest(a, b).clutter());
        assertEquals(a, RenderLimitRegistry.strictest(a, a));
    }

    private static Limits deaths(Dying rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE,
                OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, rule);
    }

    @Test
    void combinesDeathFlagsAndProtectsBothExceptionLists() {
        var a = deaths(new Dying(true, false, false, Set.of(1, 2)));
        var b = deaths(new Dying(false, true, true, Set.of(2, 3)));
        assertEquals(a, RenderLimitRegistry.strictest(a, Limits.NONE));
        assertEquals(b, RenderLimitRegistry.strictest(Limits.NONE, b));
        assertEquals(new Dying(true, true, true, Set.of(1, 2, 3)), RenderLimitRegistry.strictest(a, b).dying());
    }

    @Test
    void independentHandlesRestoreEachOther() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        var a = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, true,
                new FishingFocus(Set.of("a"), 6, Set.of("x"), 750));
        var b = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, true, true, false,
                FishingFocus.NONE);
        var first = registry.apply(a);
        var second = registry.apply(b);
        assertTrue(registry.current().hideOtherBobbers());
        assertTrue(registry.current().hideChum());
        assertEquals(a.fishingFocus(), registry.current().fishingFocus());
        second.set(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, true, true, false,
                new FishingFocus(Set.of("b"), 4, Set.of("y"), 500)));
        assertEquals(new FishingFocus(Set.of("a", "b"), 4, Set.of("x", "y"), 750), registry.current().fishingFocus());
        second.close();
        assertEquals(a, registry.current());
        first.close();
        assertTrue(registry.current().none());
    }

    @Test
    void legacyLimitsLeaveFishingAlone() {
        for (var limits : List.of(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, true))) {
            assertFalse(limits.hideOtherBobbers());
            assertFalse(limits.hideChum());
            assertEquals(FishingFocus.NONE, limits.fishingFocus());
        }
        assertTrue(Limits.NONE.none());
    }
}
