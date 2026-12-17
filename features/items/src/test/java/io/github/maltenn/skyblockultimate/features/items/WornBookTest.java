package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.WornKind.*;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WornBookTest {
    private final WornBook book = new WornBook();
    private final WornSlot cloak = WornSlot.worn("CAPE", "David's, ✦; + Cloak", "CLOAK");
    private final WornReading reading = new WornReading("menu", Map.of(CLOAK, cloak));

    @Test
    void timestampsRefreshSilentlyAndContextsRoundTrip() {
        var first = book.apply("main", reading, 10).getFirst();
        assertEquals(WornSlot.UNKNOWN, first.before());
        assertEquals(cloak.at(10), first.after());
        assertTrue(book.apply("main", reading, 20).isEmpty());
        book.apply("rift", new WornReading("menu", Map.of(CLOAK, WornSlot.EMPTY)), 30);
        var copy = WornBook.load(book.save());
        assertEquals(cloak.at(20), copy.slot("main", CLOAK));
        assertEquals(WornSlot.EMPTY.at(30), copy.slot("rift", CLOAK));
        assertEquals(WornSlot.UNKNOWN, copy.slot("rift", BELT));
    }

    @Test
    void pendingOverridesOnlySeenSlots() {
        book.apply("main", reading, 1);
        book.apply("rift", reading, 1);
        var pending = new WornBook();
        pending.apply("main", new WornReading("menu", Map.of(CLOAK, WornSlot.EMPTY, BELT, WornSlot.EMPTY)), 5);
        book.merge(pending);
        assertEquals(WornSlot.EMPTY.at(5), book.slot("main", CLOAK));
        assertEquals(WornSlot.EMPTY.at(5), book.slot("main", BELT));
        assertEquals(cloak.at(1), book.slot("rift", CLOAK));
    }

    @Test
    void rejectsEntireInvalidBookAndShortensByCodePoint() {
        book.apply("main", reading, 1);
        for (String bad : new String[]{"v2;", "broken", book.save() + ";broken", "v1;main,BELT,WORN,X,%,BELT,1",
                "v1;main,BELT,WORN,X,X,CLOAK,1", "v1;main,BELT,EMPTY,,,,-1", null}) {
            assertEquals("v1;", WornBook.load(bad).save());
        }
        assertEquals("😀".repeat(39) + "…", WornSlot.worn("X", "😀".repeat(41), "BELT").name());
    }
}
