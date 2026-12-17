package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class NameTagTextRegistryTest {
    private final Span span = new Span("1", 0, false);
    private final Tag tag = new Tag(1, "1", List.of(span));

    @Test
    void orderedAndGuarded() {
        var thread = new ClientThread();
        var errors = new AtomicInteger();
        var registry = new NameTagTextRegistry(thread, (id, during, e) -> errors.incrementAndGet());
        assertThrows(IllegalStateException.class, () -> registry.edit(tag));
        thread.bindToCurrentThread();
        assertTrue(registry.empty());
        assertTrue(registry.edit(tag).isEmpty());
        Id owner = Id.of("test");
        long start = registry.version();
        var bad = registry.add(owner, t -> { throw new AssertionError(); });
        assertTrue(registry.version() > start);
        var first = registry.add(owner, t -> Optional.of(Edit.hide()));
        var second = registry.add(owner, t -> Optional.of(Edit.text(t.spans())));
        assertTrue(registry.edit(tag).orElseThrow().hidden());
        long before = registry.version();
        first.refresh();
        assertTrue(registry.version() > before);
        before = registry.version();
        first.close();
        assertTrue(registry.version() > before);
        assertEquals(Edit.text(tag.spans()), registry.edit(tag).orElseThrow());
        assertEquals(1, errors.get());
        second.close();
        bad.close();
        assertTrue(registry.empty());
    }

    @Test
    void validatesText() {
        assertThrows(IllegalArgumentException.class, () -> new Edit(true, tag.spans()));
        assertThrows(IllegalArgumentException.class, () -> Edit.text(List.of()));
        assertThrows(IllegalArgumentException.class, () -> Edit.text(Collections.nCopies(17, span)));
        assertThrows(IllegalArgumentException.class, () -> Edit.text(List.of(new Span("a".repeat(65), 0, false))));
        assertThrows(IllegalArgumentException.class, () -> new Tag(1, "2", tag.spans()));
    }
}
