package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clear;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Veil;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VeilTest {
    @Test
    void followsItsHandle() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        var a = registry.veil();
        var b = registry.veil();
        assertEquals(List.of(), registry.veils());
        var faded = new Veil(Set.of(1, 2), 30, Set.of());
        a.set(faded);
        var seen = registry.veils();
        a.set(new Veil(Set.of(2, 1), 30, Set.of()));
        assertSame(seen, registry.veils(), "an equal veil changes nothing");
        var balls = new Veil(Set.of(), 0, Set.of(new Clear(Set.of("minecraft:fireball"), new Vec3(0, 0, 0), 10)));
        b.set(balls);
        assertEquals(List.of(faded, balls), registry.veils());
        a.close();
        a.set(faded);
        assertEquals(List.of(balls), registry.veils());
        b.set(Veil.NONE);
        assertEquals(List.of(), registry.veils());
        assertFalse(registry.veilAvailable());
        registry.reportView(true, true);
        assertTrue(registry.veilAvailable() && registry.clearAirAvailable());
    }

    @Test
    void rejectsWhatTheGameWouldDrawBadly() {
        for (int opacity : new int[] {-1, 1, 14, 100}) {
            assertThrows(IllegalArgumentException.class, () -> new Veil(Set.of(1), opacity, Set.of()));
        }
        for (double radius : new double[] {0, 33, Double.NaN}) {
            assertThrows(IllegalArgumentException.class, () -> new Clear(Set.of(), new Vec3(0, 0, 0), radius));
        }
    }
}
