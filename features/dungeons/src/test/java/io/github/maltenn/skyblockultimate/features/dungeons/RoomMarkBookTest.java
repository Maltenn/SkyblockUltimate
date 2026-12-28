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

    @Test void savedBeforePacksStaysTheSame() {
        String old = "Altar|mark|1|0|0|0|own|Door;Altar|mark|2|0|0|0|imported|;Altar|chest|3|0|0|4|learned|";
        book.load(old);
        assertEquals(old, book.save());
        assertEquals(Map.of("Mine", 1, "Imported", 1), book.packs());
        assertTrue(book.all().stream().allMatch(m -> m.look().equals(RoomMarkLook.PLAIN)));
    }

    @Test void looksPacksAndStatesSurviveSaving() {
        book.use("Route");
        book.place("Altar", P, "Jump", RoomMark.WARP);
        var mark = book.all().getFirst();
        assertTrue(book.replace(mark, mark.looking(new RoomMarkLook(0x00FF0A, "box", "large"))));
        book.place("Altar", P.add(1, 0, 0), "");
        book.use("Other");
        book.show("Route", false);
        String saved = book.save();
        var copy = new RoomMarkBook();
        copy.load(saved);
        assertEquals(book.all(), copy.all());
        assertEquals("00FF0A", copy.all().getFirst().look().hex());
        assertFalse(copy.on("Route"));
        assertEquals("Other", copy.current());
        assertEquals(saved, copy.save());
        assertThrows(IllegalArgumentException.class, () -> copy.place("Altar", P, "x"), "that pack is off");
        assertEquals(2, copy.removePack("Route"));
        assertEquals("pack|Other|use", copy.save());
    }

    @Test void garbageRowsAreDropped() {
        book.load("pack|;pack||off;pack|A|what;pack|B|off;Altar|mark|1|0|0|0|own|a|Route|GG0000||;Altar|mark|1|0|0|0|own|a|Route||cone|;"
                + "Altar|mark|1|0|0|0|own|a|  ||;Altar|chest|1|0|0|1|learned||Route|||;Altar|mark|1|0|0|0|own|a|Route|||huge;"
                + "Altar|lever|1|0|0|0|own|ok|Route|FF0000|flat|small");
        assertEquals(1, book.all().size());
        assertEquals("ok", book.all().getFirst().label());
        assertEquals("Altar|lever|1|0|0|0|own|ok|Route|FF0000|flat|small", book.save());
    }

    @Test void atMostTwentyPacks() {
        for (int i = 0; i < 20; i++) {
            book.use("P" + i);
            book.place("Altar", new Vec3(i, 0, 0), "");
        }
        assertThrows(IllegalArgumentException.class, () -> book.use("One more"));
        assertEquals("P3", book.use("p3"));
        var mark = book.all().getFirst();
        assertThrows(IllegalArgumentException.class, () -> book.replace(mark, mark.in("One more")));
        assertThrows(IllegalArgumentException.class, () -> book.merge(List.of(new RoomMark("Altar", "mark", 99, 0, 0, "", 0,
                "imported", RoomMarkLook.PLAIN, "One more")), true));
        assertEquals(20, book.all().size());
    }

    @Test void placedSecretsDoNotFeedLearning() {
        book.place("Altar", P, "Mine");
        var own = book.all().getFirst();
        book.replace(own, own.as("chest"));
        assertTrue(book.learn("Altar", "chest", P, taken, true).orElseThrow().fresh());
        assertEquals("own", book.all().getFirst().source());
        assertFalse(book.take("Altar", "chest", P, taken), "same spot as the learned one");
        assertTrue(taken.contains(book.all().getFirst().spot()));
        taken.clear();
        assertTrue(book.take("Altar", "trapped_chest", P.add(1, 0, 0), taken));
        assertFalse(book.take("Altar", "chest", P.add(0, 1, 0), new HashSet<>()));
    }

    @Test void aPlacedMarkOnALearnedSecretOfItsKindSurvivesSaving() {
        book.learn("Altar", "chest", P, taken, true);
        book.place("Altar", P, "Behind the wall", "chest");
        assertEquals(2, book.all().size());
        var copy = new RoomMarkBook();
        copy.load(book.save());
        assertEquals(book.all(), copy.all());
    }

    @Test void aFullBookKeepsItsPackStates() {
        book.use("Route");
        for (String room : RoomMarkBook.ROOMS.stream().limit(25).toList())
            for (int x = 0; x < 24; x++) book.place(room, new Vec3(x, 0, 0), "");
        book.show("Route", false);
        var copy = new RoomMarkBook();
        copy.load(book.save());
        assertEquals(600, copy.all().size());
        assertFalse(copy.on("Route"));
        assertEquals("Route", copy.current());
    }

    @Test void aPackImportedAgainAfterItWasClearedShows() {
        var theirs = List.of(new RoomMark("Altar", "mark", 1, 0, 0, "", 0, "imported", RoomMarkLook.PLAIN, "Route"));
        book.merge(theirs, true);
        book.show("Route", false);
        assertEquals(1, book.clear(null, "imported"));
        book.merge(theirs, true);
        assertTrue(book.on("Route"));
    }

    private static RoomMark foreign(String room, int x, int y) {
        return new RoomMark(room, "mark", x, y, 0, "", 0, RoomMark.WAITING, new RoomMarkLook(-1, "box", ""), "Odin");
    }

    @Test void marksOfAnotherModWaitForTheHeightOfTheirRoom() {
        book.place("Altar", new Vec3(1, -30, 0), "Mine");
        var brought = book.bring(List.of(foreign("Altar", 1, 70), foreign("Altar", 2, 70), foreign("Altar", 3, 300), foreign("Andesite", 2, 70)), true);
        assertEquals(4, brought.added().size());
        var copy = new RoomMarkBook();
        copy.load(book.save());
        assertEquals(book.all(), copy.all());
        assertTrue(book.settle("Altar", 100));
        assertFalse(book.settle("Altar", 100));
        // One stood on a mark of the player, one lay far above the roof.
        assertEquals(List.of(1, 2), book.inRoom("Altar").stream().map(RoomMark::x).toList());
        assertEquals("pack", book.inRoom("Altar").getLast().source());
        assertEquals(-30, book.inRoom("Altar").getLast().y());
        assertTrue(book.inRoom("Andesite").getFirst().waiting());
        copy.load(book.save());
        assertEquals(book.all(), copy.all());
        assertEquals(new RoomMarkBook.Brought(List.of(), 2, 0), copy.bring(List.of(foreign("Altar", 2, 70), foreign("Andesite", 2, 70)), true),
                "the roof is remembered, so the same pack brings nothing twice");
        assertEquals(2, book.undo(brought.added()));
        assertEquals(List.of("Mine"), book.all().stream().map(RoomMark::label).toList());
        assertEquals(2, copy.clear(null, "imported"));
    }

    @Test void aBigPackLeavesRoomForThePlayer() {
        var many = new ArrayList<RoomMark>();
        for (String room : RoomMarkBook.ROOMS) for (int x = 0; x < 61; x++) many.add(foreign(room, x, 70));
        var brought = book.bring(many, true);
        assertEquals(RoomMarkBook.FOREIGN, brought.added().size());
        assertEquals(many.size() - RoomMarkBook.FOREIGN, brought.over());
        assertTrue(brought.added().stream().filter(m -> m.room().equals(brought.added().getFirst().room())).count() <= RoomMarkBook.FOREIGN_ROOM);
        assertTrue(book.place("Altar", P, "Mine"));
        assertTrue(book.learn("Altar", "chest", P, taken, true).isPresent());
        var copy = new RoomMarkBook();
        copy.load(book.save());
        assertEquals(book.all(), copy.all());
    }

    @Test void theirMineIsNeverASecondMine() {
        book.merge(List.of(new RoomMark("Altar", "mark", 1, 0, 0, "", 0, "imported", RoomMarkLook.PLAIN, "mine")), true);
        assertEquals(Map.of("Imported", 1), book.packs());
    }
}
