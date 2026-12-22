package io.github.maltenn.skyblockultimate.core.item;

import static io.github.maltenn.skyblockultimate.api.item.InventoryParts.Part.RECIPE_BOOK;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;

class InventoryPartRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final InventoryPartRegistry registry = new InventoryPartRegistry(thread);

    @Test
    void snapshotsAreImmutableAndOwnedIndependently() {
        thread.bindToCurrentThread();
        var parts = new HashSet<>(Set.of(RECIPE_BOOK));
        var first = registry.hide(parts);
        parts.clear();
        var second = registry.hide(parts);
        var snapshot = registry.current();
        assertEquals(Set.of(RECIPE_BOOK), snapshot);
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        second.set(snapshot);
        first.close();
        first.close();
        assertEquals(1, registry.handles());
        assertEquals(snapshot, registry.current());
        second.set(Set.of());
        first.set(snapshot);
        assertTrue(registry.current().isEmpty());
        assertEquals(Set.of(RECIPE_BOOK), snapshot);
        second.close();
        assertEquals(0, registry.handles());
    }

    @Test
    void availabilityAndThreadChecks() throws Exception {
        thread.bindToCurrentThread();
        var handle = registry.hide(Set.of());
        var task = new FutureTask<Void>(() -> {
            assertThrows(IllegalStateException.class, () -> registry.hide(Set.of()));
            assertThrows(IllegalStateException.class, () -> handle.set(Set.of()));
            assertThrows(IllegalStateException.class, handle::close);
            assertThrows(IllegalStateException.class, registry::current);
            assertThrows(IllegalStateException.class, registry::handles);
            assertThrows(IllegalStateException.class, () -> registry.available(RECIPE_BOOK));
            assertThrows(IllegalStateException.class, () -> registry.report(RECIPE_BOOK, true));
            return null;
        });
        Thread.startVirtualThread(task);
        task.get();
        assertFalse(registry.available(RECIPE_BOOK));
        registry.report(RECIPE_BOOK, true);
        assertTrue(registry.available(RECIPE_BOOK));
        registry.report(RECIPE_BOOK, false);
        assertFalse(registry.available(RECIPE_BOOK));
    }
}
