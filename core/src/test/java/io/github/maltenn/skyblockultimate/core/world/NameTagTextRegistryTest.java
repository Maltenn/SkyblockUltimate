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
    void hidingWinsWhoeverAskedFirst() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new NameTagTextRegistry(thread, (id, during, e) -> fail(e));
        var text = Edit.text(List.of(new Span("one", 0, false)));
        registry.add(Id.of("first"), t -> Optional.of(text));
        registry.add(Id.of("second"), t -> Optional.of(Edit.text(t.spans())));
        var hide = registry.add(Id.of("third"), t -> Optional.of(Edit.hide()));
        assertTrue(registry.edit(tag).orElseThrow().hidden());
        hide.close();
        assertEquals(text, registry.edit(tag).orElseThrow());
    }

    @Test
    void validatesText() {
        assertThrows(IllegalArgumentException.class, () -> new Edit(true, tag.spans()));
        assertThrows(IllegalArgumentException.class, () -> Edit.text(List.of()));
        assertThrows(IllegalArgumentException.class, () -> Edit.text(Collections.nCopies(17, span)));
        assertThrows(IllegalArgumentException.class, () -> Edit.text(List.of(new Span("a".repeat(65), 0, false))));
        assertThrows(IllegalArgumentException.class, () -> new Tag(1, "2", tag.spans()));
    }

    @Test
    void playerPipelineIsIndependentOrderedAndGuarded() {
        var thread = new ClientThread();
        var errors = new AtomicInteger();
        var registry = new NameTagTextRegistry(thread, (id, during, e) -> errors.incrementAndGet());
        var player = new PlayerTag(1, "Name", "uuid", "1", tag.spans());
        var owner = Id.of("test");
        assertThrows(IllegalStateException.class, () -> registry.addPlayers(owner, t -> Optional.empty()));
        thread.bindToCurrentThread();
        assertThrows(IllegalArgumentException.class, () -> new PlayerTag(1, "Name", "uuid", "2", tag.spans()));
        var stands = new AtomicInteger();
        registry.add(owner, t -> { stands.incrementAndGet(); return Optional.empty(); });
        var bad = registry.addPlayers(owner, t -> { throw new AssertionError(); });
        var first = registry.addPlayers(owner, t -> Optional.of(Edit.hide()));
        var last = registry.addPlayers(owner, t -> Optional.of(Edit.text(t.spans())));
        assertEquals(3, registry.playerSize());
        assertTrue(registry.editPlayer(player).orElseThrow().hidden());
        assertEquals(0, stands.get());
        assertTrue(registry.edit(tag).isEmpty());
        long version = registry.version();
        first.refresh();
        assertEquals(++version, registry.version());
        first.close();
        assertEquals(++version, registry.version());
        assertEquals(Edit.text(tag.spans()), registry.editPlayer(player).orElseThrow());
        assertEquals(1, errors.get());
        bad.close();
        last.close();
        assertTrue(registry.playersEmpty());
        assertEquals(1, registry.size());
    }

    /** The kernel switches a feature off at its third error, which closes its rewriter during the loop. */
    @Test
    void aRewriterRemovedWhileItFailsDoesNotStopTheOthers() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var bad = new Handle[1];
        var registry = new NameTagTextRegistry(thread, (id, during, e) -> bad[0].close());
        bad[0] = registry.add(Id.of("bad"), t -> { throw new IllegalStateException(); });
        registry.add(Id.of("silent"), t -> Optional.empty());
        registry.add(Id.of("good"), t -> Optional.of(Edit.hide()));
        assertTrue(registry.edit(tag).orElseThrow().hidden());
        assertEquals(2, registry.size());
    }
}
