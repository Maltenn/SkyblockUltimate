package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class RecipeRegistryTest {
    private static Recipe row(String output) {
        return new Recipe("one", RecipeKind.CRAFTING,
                List.of(new RecipeStack("A", 1, 0), new RecipeStack("A", 1, 1)),
                List.of(new RecipeStack(output, 1, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test
    void firstIdWinsAndRepeatedInputsOnlyMatchOnce() {
        var registry = new RecipeRegistry(Runnable::run);
        var handle = registry.load(() -> List.of(row("B"), row("C")));
        assertEquals(List.of(row("B")), registry.producing("B"));
        assertEquals(List.of(row("B")), registry.byKind(RecipeKind.CRAFTING));
        assertTrue(registry.byKind(RecipeKind.FORGE).isEmpty());
        assertEquals(List.of(row("B")), registry.using("A"));
        assertTrue(registry.producing("C").isEmpty());
        assertEquals(1, registry.size());
        assertEquals(1, registry.version());
        assertFalse(registry.available());
        assertThrows(IllegalStateException.class, () -> registry.load(List::of));
        var snapshot = registry.all();
        handle.close();
        handle.close();
        assertEquals(2, registry.version());
        assertEquals(0, registry.size());
        assertTrue(registry.using("A").isEmpty());
        assertEquals(1, snapshot.size());
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
    }

    @Test
    void closingBeforeCompletionCannotResurrectOldRows() {
        var queued = new ArrayList<Runnable>();
        var registry = new RecipeRegistry(queued::add);
        registry.load(() -> List.of(row("B"))).close();
        registry.load(() -> List.of(row("C")));
        queued.getLast().run();
        queued.getFirst().run();
        assertEquals(List.of(row("C")), registry.all());
        assertEquals(1, registry.version());
    }

    @Test
    void supplierRunsOnProvidedWorker() {
        var thread = new AtomicReference<Thread>();
        try (var io = Executors.newSingleThreadExecutor()) {
            var registry = new RecipeRegistry(io);
            registry.load(() -> {
                thread.set(Thread.currentThread());
                return List.of(row("B"));
            });
        }
        assertNotNull(thread.get());
        assertNotSame(Thread.currentThread(), thread.get());
    }
}
