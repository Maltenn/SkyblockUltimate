package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.everyday.ServerBook.*;

class ServerBookTest {
    private final Key hub = new Key("hub", "m24B");

    @Test void persistenceAndIsolation() {
        var book = new ServerBook();
        var entry = new Entry(1000, 200, 3, new ServerAge.Reading(88, 900));
        book.put(hub, entry);
        book.put(new Key("hub", "M24B"), entry);
        book.put(new Key("combat_3", "m24B"), entry);
        var copy = load("bad\nhub,m1,x,2,1\nhub,m2,61001,2,1\n" + book.save(), 1000);
        assertEquals(3, copy.recent().size());
        assertEquals(entry, copy.get(hub));
        assertEquals(0, entry.away(500));
        copy.merge(load("hub,m24B,2000,10,2", 2000));
        assertEquals(new Entry(2000, 10, 3, null), copy.get(hub));
        copy.prune(86401001);
        assertEquals(1, copy.recent().size());
        assertTrue(load(copy.save(), 86402001).recent().isEmpty());
    }

    @Test void oldestFallsOut() {
        var book = new ServerBook();
        for (int i = 201; i > 0; i--) book.put(new Key("hub", "m" + i), new Entry(i, 1, 1, null));
        assertEquals(200, book.recent().size());
        assertNull(book.get(new Key("hub", "m1")));
    }
}
