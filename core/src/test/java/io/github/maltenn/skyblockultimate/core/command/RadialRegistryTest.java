package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;

class RadialRegistryTest {
    @Test void orderedBoundedAndOwned() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var registry = new RadialRegistry(thread, (id, where, error) -> errors.add(id));
        assertTrue(registry.open().isEmpty());
        var owner = Id.of("everyday.radial");
        var first = new MenuButton("pets", "Pets", "BONE", "pets", State.NORMAL, false);
        var next = new MenuButton("hub", "Hub", "COMPASS", "hub", State.CURRENT, false);
        var a = registry.add(owner, () -> List.of(first));
        var bad = registry.add(Id.of("test.bad"), () -> { throw new IllegalStateException(); });
        var b = registry.add(owner, () -> Collections.nCopies(9, next));
        var slices = registry.open();
        assertEquals(8, slices.size());
        assertSame(first, slices.getFirst());
        assertEquals(Collections.nCopies(7, next), slices.subList(1, 8));
        assertEquals(List.of(Id.of("test.bad")), errors);
        var used = new ArrayList<MenuButton>();
        var sub = registry.onUsed(owner, used::add);
        registry.used(first);
        sub.close();
        registry.used(first);
        assertEquals(List.of(first), used);
        long revision = registry.revision();
        a.close();
        bad.close();
        b.close();
        assertEquals(revision + 3, registry.revision());
        assertTrue(registry.open().isEmpty());
        var failure = assertThrows(CompletionException.class, () -> CompletableFuture.runAsync(registry::open).join());
        assertInstanceOf(IllegalStateException.class, failure.getCause());
    }
}
