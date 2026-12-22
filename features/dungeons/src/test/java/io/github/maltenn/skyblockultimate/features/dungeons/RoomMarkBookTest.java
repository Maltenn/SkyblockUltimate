package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class RoomMarkBookTest {
    private final RoomMarkBook book = new RoomMarkBook();
    private final Set<RoomMark.Spot> taken = new HashSet<>();
    private static final Vec3 P = new Vec3(4, -20, 9);

    @Test void damagedRowsAndCleanLabels() {
        assertTrue(book.place("Altar", P, "old"));
        assertFalse(book.place("Altar", P, "a;|§\n\tb" + "x".repeat(40)));
        book.learn("Altar", "chest", P, taken, true);
        String saved = book.save();
        book.load("bad;Altar|mark|4|11|1|0|own|no;" + saved + ";Altar|bat|a|2|3|1|learned|");
        assertEquals(saved, book.save());
        assertEquals("ab" + "x".repeat(22), book.all().getFirst().label());
        assertEquals(1, book.clear("Altar", "learned"));
        book.remove(book.all().getFirst());
        assertTrue(book.all().isEmpty());
    }

    @Test void capacityAndAtomicMerge() {
        var rooms = RoomMarkBook.ROOMS.stream().limit(26).toList();
        for (int i = 0; i < 25; i++) {
            String room = rooms.get(i);
            for (int x = 0; x < 24; x++) book.place(room, new Vec3(x, 0, 0), "");
            assertThrows(IllegalArgumentException.class, () -> book.place(room, P, ""));
            assertTrue(book.learn(room, "chest", P, taken, true).isEmpty());
            if (i == 0) assertThrows(IllegalArgumentException.class, () -> book.merge(List.of(
                    new RoomMark(rooms.getLast(), "mark", 1, 0, 0, "", 0, "imported"),
                    new RoomMark(room, "mark", 99, 0, 0, "", 0, "imported")), true));
        }
        assertTrue(book.inRoom(rooms.getLast()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> book.place(rooms.getLast(), P, ""));
        assertTrue(book.learn(rooms.getLast(), "bat", P, taken, true).isEmpty());
        assertEquals(600, book.all().size());
    }

    @Test void distancesAndSecondRun() {
        for (var entry : Map.of("trapped_chest", 1, "essence", 0, "lever", 0, "item", 3, "bat", 8).entrySet()) {
            book.load("");
            taken.clear();
            String kind = entry.getKey();
            var first = book.learn("Altar", kind, P, taken, true).orElseThrow();
            assertEquals(entry.getValue() <= 1, first.mark().known());
            var edge = P.add(entry.getValue(), 0, 0);
            assertTrue(book.learn("Altar", kind, edge, taken, true).isEmpty());
            taken.clear();
            var second = book.learn("Altar", kind, edge, taken, true).orElseThrow();
            assertFalse(second.fresh());
            assertTrue(second.mark().known());
            assertEquals(2, second.mark().hits());
            assertTrue(book.learn("Altar", kind, edge.add(1, 0, 0), taken, true).orElseThrow().fresh());
        }
    }

    @Test void verticalChestAndLoot() {
        book.learn("Altar", "chest", P, taken, true);
        assertTrue(book.learn("Altar", "trapped_chest", P.add(0, 1, 0), taken, true).orElseThrow().fresh());
        assertTrue(book.learn("Altar", "item", P.add(0, 0, 3), taken, true).isEmpty());
        assertTrue(book.learn("Altar", "item", P.add(0, 0, 4), taken, true).isPresent());
    }
}
