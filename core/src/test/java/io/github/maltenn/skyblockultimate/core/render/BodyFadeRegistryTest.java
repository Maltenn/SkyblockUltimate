package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BodyFadeRegistryTest {
    private final BodyFadeRegistry registry;

    BodyFadeRegistryTest() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        registry = new BodyFadeRegistry(thread);
    }

    @Test
    void newestHandleWinsAndClosingGivesBack() {
        var first = registry.fade();
        var second = registry.fade();
        first.set(Set.of(1, 2), 30);
        second.set(Set.of(2, 3), 60);
        assertEquals(Map.of(1, 30, 2, 60, 3, 60), registry.current());
        second.close();
        second.set(Set.of(4), 50);
        assertEquals(Map.of(1, 30, 2, 30), registry.current());
        first.close();
        assertEquals(Map.of(), registry.current());
    }

    @Test
    void neverHidesABodyAndKeepsAnEqualSnapshot() {
        var handle = registry.fade();
        handle.set(Set.of(1), 0);
        assertEquals(Map.of(1, 15), registry.current());
        var before = registry.current();
        handle.set(Set.of(1), 15);
        assertSame(before, registry.current());
        handle.set(Set.of(1), 100);
        assertEquals(Map.of(), registry.current());
    }
}
