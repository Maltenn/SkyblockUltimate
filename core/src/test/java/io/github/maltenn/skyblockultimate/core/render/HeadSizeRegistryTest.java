package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.render.HeadSizeRegistry.Sizes;
import org.junit.jupiter.api.Test;

class HeadSizeRegistryTest {
    @Test
    void newestPairWinsAndClosedHandlesStayClosed() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new HeadSizeRegistry(thread);
        assertFalse(registry.available());
        registry.report(true);
        assertTrue(registry.available());
        var first = registry.show(Integer.MIN_VALUE, Integer.MAX_VALUE);
        assertEquals(50, registry.current().menus());
        assertEquals(200, registry.current().hotbar());
        var last = registry.show(100, 75);
        first.set(119, 90);
        assertEquals(new Sizes(100, 75), registry.current());
        last.set(280, 10);
        assertEquals(200, registry.current().menus());
        assertEquals(50, registry.current().hotbar());
        last.close();
        last.close();
        last.set(100, 100);
        assertEquals(new Sizes(119, 90), registry.current());
        first.close();
        assertEquals(new Sizes(100, 100), registry.current());
    }
}
