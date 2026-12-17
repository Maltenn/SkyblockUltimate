package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Kind;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Seen;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OtherHooksTest {
    private static final Limits RULE = limits(new OtherHooks(true, Set.of(" Sam ", ""), 2, Set.of("wake")));

    private static Limits limits(OtherHooks hooks) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, true, false,
                FishingFocus.NONE, hooks);
    }

    @Test
    void countIncludesKeptAndUnknownButExcludesOwnAndFar() {
        var hooks = List.of(new Seen(1, Kind.FISHING_HOOK, false, "sam", false, false, true, 24),
                new Seen(2, Kind.FISHING_HOOK, false, "", false, false, true, 2),
                new Seen(3, Kind.FISHING_HOOK, false, "me", false, false, false, 2),
                new Seen(4, Kind.FISHING_HOOK, false, "sam2", false, false, true, 25));
        assertEquals(2, RenderPlan.otherHooksNear(hooks, Stats.CROWD_RADIUS));
        assertEquals(Set.of(2, 4), RenderPlan.hidden(hooks, RULE));
    }

    @Test
    void onlyListedNearerHiddenParticles() {
        assertTrue(RenderPlan.dropHookParticle("wake", 2, 3, RULE));
        assertFalse(RenderPlan.dropHookParticle("wake", 2, 2, RULE));
        assertFalse(RenderPlan.dropHookParticle("wake", 2, 1, RULE));
        assertFalse(RenderPlan.dropHookParticle("wake", 3, 4, RULE));
        assertFalse(RenderPlan.dropHookParticle("rain", 1, 2, RULE));
        assertFalse(RenderPlan.dropHookParticle("wake", 0, 2,
                limits(new OtherHooks(true, Set.of(), 0, Set.of("wake")))));
        for (double bad : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new OtherHooks(false, Set.of(), bad, Set.of()));
        }
    }

    @Test
    void mergeAndReport() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        assertEquals(Stats.NONE, registry.stats());
        registry.apply(RULE);
        registry.apply(limits(new OtherHooks(false, Set.of("Jo"), 4, Set.of("pop"))));
        assertEquals(new OtherHooks(true, Set.of("sam", "jo"), 4, Set.of("wake", "pop")),
                registry.current().otherHooks());
        var report = new Stats(3, 2, 4, 20, 8, 60, true);
        registry.report(report);
        assertEquals(report, registry.stats());
    }

    @Test
    void legacyConstructors() {
        for (Limits old : List.of(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE))) {
            assertEquals(OtherHooks.NONE, old.otherHooks());
            assertTrue(old.none());
        }
    }
}
