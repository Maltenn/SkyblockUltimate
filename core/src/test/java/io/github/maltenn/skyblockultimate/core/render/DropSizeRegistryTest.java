package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Map;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;

class DropSizeRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final DropSizeRegistry registry = new DropSizeRegistry(thread);

    @Test
    void newestHandleWinsOnlyItsOwnRarities() {
        thread.bindToCurrentThread();
        var first = registry.show(Map.of(Rarity.COMMON, 75, Rarity.EPIC, 150));
        var last = registry.show(Map.of(Rarity.COMMON, 125));
        var merged = registry.current();
        assertEquals(Map.of(Rarity.COMMON, 125, Rarity.EPIC, 150), merged);
        first.set(Map.of(Rarity.COMMON, 80, Rarity.EPIC, 150));
        assertSame(merged, registry.current());
        last.close();
        last.close();
        last.set(Map.of(Rarity.COMMON, 90));
        assertEquals(Map.of(Rarity.COMMON, 80, Rarity.EPIC, 150), registry.current());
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
            assertThrows(IllegalStateException.class, registry::handles);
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
