package io.github.maltenn.skyblockultimate.features.items;

import java.util.List;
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

    @Test
    void tooltipsRoundTripAndNeverCountAsAChange() {
        var lines = List.of("§6David's Cloak", "", "§7Health: §a+50, ✦; 100%", "§6§lLEGENDARY CLOAK");
        book.apply("main", new WornReading("menu", Map.of(CLOAK, cloak.withTip(lines))), 10);
        assertEquals(lines, WornBook.load(book.save()).slot("main", CLOAK).tip());
        assertTrue(book.apply("main", new WornReading("menu", Map.of(CLOAK, cloak.withTip(List.of("Kills: 2")))), 20).isEmpty());
        assertEquals(List.of("Kills: 2"), book.slot("main", CLOAK).tip());
        // A book saved before tooltips were kept has seven fields.
        var old = WornBook.load("v1;main,CLOAK,WORN,CAPE,Cape,CLOAK,5");
        assertEquals("Cape", old.slot("main", CLOAK).name());
        assertTrue(old.slot("main", CLOAK).tip().isEmpty());
        assertEquals(80, cloak.withTip(java.util.Collections.nCopies(200, "x".repeat(900))).tip().size());
    }
}
