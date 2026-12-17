package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.EffigyBook.State;
import io.github.maltenn.skyblockultimate.features.world.EffigyCatalog.Effigy;
import java.util.List;
import org.junit.jupiter.api.Test;

class EffigyBookTest {
    private final Vec3 tag = new Vec3(-.2, 66.5, 2);
    private final EffigyBook book = EffigyBook.restore(List.of(), "");

    @Test
    void learnsMatchesAndCaps() {
        assertNull(book.observe("unknown", tag, 0));
        var first = book.observe("Respawn 3s (or click!)", tag, 0);
        assertTrue(first.learned());
        assertEquals("-1,64,2", book.learned());
        var near = book.observe("Break it!", tag.add(2, 4, 0), 1);
        assertFalse(near.learned());
        assertSame(first.slot(), near.slot());
        assertEquals(State.STANDING, near.slot().state);
        for (int i = 1; i < 6; i++)
            assertEquals(i + 1, book.observe("Break it!", tag.add(i * 20, 0, 0), 2).slot().index);
        assertNull(book.observe("Break it!", tag.add(140, 0, 0), 3));
        assertEquals(book.learned(), EffigyBook.restore(List.of(), "oops;1,x,2;" + book.learned()).learned());
    }

    @Test
    void fillsGapsAndKeepsBundled() {
        var row = new Effigy(2, 50, 64, 2);
        var restored = EffigyBook.restore(List.of(row), "50,64,2;-1,64,2");
        assertEquals(3, restored.observe("Break it!", tag.add(20, 0, 0), 1).slot().index);
        assertEquals("-1,64,2;19,64,2", restored.learned());
        restored.resetStates();
        assertTrue(restored.slots.stream().allMatch(s -> s.state == State.UNKNOWN));
        assertEquals("-1,64,2;19,64,2", restored.learned());
        restored.forget();
        assertEquals("", restored.learned());
        assertEquals(row, restored.slots.get(1).position);
        assertNull(restored.slots.getFirst().position);
    }

    @Test
    void deadlineAndFallback() {
        var slot = book.observe("Respawn 3s (or click!)", tag, 7).slot();
        assertEquals(State.BROKEN, slot.state);
        assertTrue(book.tick(3006).isEmpty());
        assertEquals(List.of(slot), book.tick(3007));
        assertEquals(State.DUE, slot.state);
        assertTrue(book.tick(3008).isEmpty());
        book.observe("Break it!", tag, 4000);
        book.respawnMinutes(2);
        book.observe("Respawn (or click!)", tag, 5000);
        book.observe("Respawn (or click!)", tag, 6000);
        assertEquals(125000, slot.respawnAt);
        book.respawnMinutes(1);
        assertEquals(65000, slot.respawnAt);
    }
}
