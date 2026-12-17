package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TooltipRegistryTest {
    @Test
    void registrationWinsBeforeSortingAndBadWritersAreIsolated() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> errors.add(owner));
        var item = new SkyblockItem("TEST", Optional.empty(), "", List.of("a", "b", "c"), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
                List.of(), Optional.empty(), Map.of());
        assertTrue(registry.isEmpty());
        var second = new LoreEdit(1, 3, List.of(LoreLine.original(2)));
        var first = new LoreEdit(0, 1, List.of());
        var sub = registry.rewriteLore(Id.of("test.good"), (i, shift) -> Optional.of(second));
        assertFalse(registry.isEmpty());
        sub.close();
        assertTrue(registry.isEmpty());
        registry.rewriteLore(Id.of("test.good"), (i, shift) -> Optional.of(second));
        registry.rewriteLore(Id.of("test.overlap"), (i, shift) -> Optional.of(new LoreEdit(0, 2, List.of())));
        registry.rewriteLore(Id.of("test.range"), (i, shift) -> Optional.of(new LoreEdit(3, 4, List.of())));
        registry.rewriteLore(Id.of("test.large"), (i, shift) -> Optional.of(
                new LoreEdit(0, 1, Collections.nCopies(81, LoreLine.original(0)))));
        var bad = registry.rewriteLore(Id.of("test.throw"), (i, shift) -> { throw new AssertionError(); });
        registry.rewriteLore(Id.of("test.first"), (i, shift) -> shift ? Optional.of(first) : Optional.empty());
        assertEquals(List.of(first, second), registry.loreEdits(item, true));
        bad.close();
        assertEquals(List.of(second), registry.loreEdits(item, false));
        assertEquals(List.of(Id.of("test.overlap"), Id.of("test.range"), Id.of("test.large"),
                Id.of("test.throw")), errors);
        assertThrows(IllegalArgumentException.class, () -> LoreLine.of());
        assertThrows(IllegalArgumentException.class, () -> new LoreEdit(2, 1, List.of()));
    }
}
