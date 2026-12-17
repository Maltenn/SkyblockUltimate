package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderLimitRegistryTest {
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
