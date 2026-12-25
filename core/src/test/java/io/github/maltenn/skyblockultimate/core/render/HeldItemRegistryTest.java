package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.HeldItems.View;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import org.junit.jupiter.api.Test;

class HeldItemRegistryTest {
    @Test
    void lastOpenOwnerWins() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new HeldItemRegistry(thread);
        var a = new View(80, 0, 0, 0, 100, false, false);
        var b = new View(70, 1, 1, 1, 120, true, true);
        var first = registry.show(a);
        var second = registry.show(b);
        first.set(b);
        second.set(a);
        assertSame(a, registry.current());
        second.close();
        second.close();
        second.set(a);
        assertSame(b, registry.current());
        first.close();
        assertNull(registry.current());
    }

    @Test
    void staysStillWhileAnyoneAsks() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new HeldItemRegistry(thread);
        var first = registry.keepStill();
        var second = registry.keepStill();
        first.close();
        first.close();
        assertTrue(registry.still());
        second.close();
        assertFalse(registry.still());
    }

    @Test
    void boundsAndNonFiniteInputs() {
        assertEquals(new View(60, 8, -5, 5, 200, true, false),
                new View(-1, 30, -30, 30, 500, true, false));
        assertEquals(new View(120, -20, 20, -20, 50, false, true),
                new View(300, -30, 30, -30, 0, false, true));
        float nan = Float.NaN;
        assertEquals(new View(100, 0, 0, 0, 100, false, false),
                new View(nan, nan, Float.POSITIVE_INFINITY, nan, nan, false, false));
    }

    @Test
    void speedChangesOnlyDrawnProgress() {
        var fast = new View(80, 0, 0, 0, 200, false, false);
        assertEquals(.5f, fast.progress(1.5f, 6));
        assertEquals(1f, fast.progress(5f, 6));
        assertEquals(0f, fast.progress(Float.NaN, 6));
        assertEquals(0f, fast.progress(3, 0));
    }
}
