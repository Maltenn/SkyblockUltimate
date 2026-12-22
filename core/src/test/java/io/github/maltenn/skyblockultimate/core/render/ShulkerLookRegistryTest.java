package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Map;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;

class ShulkerLookRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final ShulkerLookRegistry registry = new ShulkerLookRegistry(thread);

    @Test
    void newestHandleWinsOnlyItsOwnSources() {
        thread.bindToCurrentThread();
        var first = registry.show(Map.of(" Green ", "red", "yellow", "pink"));
        var last = registry.show(Map.of("green", "blue"));
        var merged = registry.current();
        assertEquals(Map.of("green", "blue", "yellow", "pink"), merged);
        first.set(Map.of("green", "orange", "yellow", "pink"));
        assertSame(merged, registry.current());
        assertThrows(IllegalArgumentException.class, () -> last.set(Map.of("red", "oops")));
        assertSame(merged, registry.current());
        last.close();
        last.close();
        last.set(Map.of("green", "black"));
        assertEquals(Map.of("green", "orange", "yellow", "pink"), registry.current());
        first.close();
        assertTrue(registry.current().isEmpty());
    }

    @Test
    void confinedToClientThread() throws Exception {
        thread.bindToCurrentThread();
        var handle = registry.show(Map.of());
        var task = new FutureTask<Void>(() -> {
            assertThrows(IllegalStateException.class, () -> registry.show(Map.of()));
            assertThrows(IllegalStateException.class, () -> handle.set(Map.of()));
            assertThrows(IllegalStateException.class, handle::close);
            assertThrows(IllegalStateException.class, registry::current);
            assertThrows(IllegalStateException.class, registry::available);
            assertThrows(IllegalStateException.class, () -> registry.report(true));
            return null;
        });
        Thread.startVirtualThread(task);
        task.get();
        assertFalse(registry.available());
        registry.report(true);
        assertTrue(registry.available());
    }
}
