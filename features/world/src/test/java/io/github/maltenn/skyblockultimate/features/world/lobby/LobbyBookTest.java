package io.github.maltenn.skyblockultimate.features.world.lobby;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class LobbyBookTest {
    private static final LobbyPlaces PLACES = LobbyPlaces.BUNDLED;
    private final LobbyBook book = new LobbyBook(PLACES);

    private static Optional<Vec3> at(String lobby, int index) { return Optional.of(PLACES.in(lobby).get(index - 1).center()); }
    private static Optional<Vec3> nowhere(int n) { return Optional.of(new Vec3(1000 + n * 50, 60, 1000)); }

    @Test
    void theBundledList() {
        assertEquals(2026, PLACES.year());
        assertEquals(18, PLACES.lobbies().size());
        assertEquals(40, PLACES.in("lobby").size());
        assertEquals(95, PLACES.lobbies().values().stream().mapToInt(List::size).sum());
        assertEquals(List.of(new Vec3(10.5, 65, .5), new Vec3(54.5, 24, 59.5)), PLACES.in("lobby").get(13).ways());
        for (var places : PLACES.lobbies().values()) for (var a : places) for (var b : places)
            assertTrue(a == b || a.center().distanceTo(b.center()) > 2 * LobbyPlaces.MATCH_BLOCKS, a + " " + b);
        for (String lobby : PLACES.lobbies().keySet()) {
            String name = LobbyPlaces.name(lobby);
            assertTrue(name.equals("Main lobby") || !name.endsWith("lobby"), lobby);
        }
        assertEquals("Skyclash", LobbyPlaces.name("skyclashlobby"));
    }

    @Test
    void oneWrongRowEmptiesTheList() {
        String row = "2026,lobby,1,1,2,3,,SKYHANNI_REPO,\n";
        assertEquals(1, LobbyPlaces.parse(row).in("lobby").size());
        for (String bad : List.of("2025,lobby,2,1,2,3,,X,", "2026,lobby,3,1,2,3,,X,", "2026,lobby,2,1,2,3,4 5,X,",
                "2026,lobby,2,a,2,3,,X,", "2026,lobby,2,1,2,3,,,", "2026,lobby")) {
            assertSame(LobbyPlaces.NONE, LobbyPlaces.parse(row + bad), bad);
        }
        assertSame(LobbyPlaces.NONE, LobbyPlaces.parse(""));
    }

    @Test
    void ticksOnceAndNeverTheNeighbour() {
        assertEquals(7, book.tick("lobby", at("lobby", 7)).orElseThrow().index());
        assertTrue(book.tick("lobby", at("lobby", 7)).isEmpty());
        assertTrue(book.tick("lobby", Optional.empty()).isEmpty());
        assertEquals(39, book.missing("lobby").size());
        assertEquals(5, book.missing("bedwarslobby").size());
        assertTrue(book.missing("nolobby").isEmpty());
    }

    @Test
    void theirFindsWinOverOurList() {
        book.tick("lobby", at("lobby", 1));
        for (int i = 0; i < 3; i++) {
            book.tick("lobby", nowhere(i));
            book.tick("lobby", nowhere(i));
        }
        assertEquals(39, book.missing("lobby").size(), "three besides one");
        book.tick("lobby", nowhere(3));
        assertTrue(book.missing("lobby").isEmpty(), "the list is not for this map");
        assertEquals(5, book.missing("swlobby").size(), "but the others may be right");
        assertTrue(LobbyBook.restore(PLACES, book.save()).missing("lobby").isEmpty());
        book.tick("lobby", at("lobby", 2));
        assertEquals(38, book.missing("lobby").size());
    }

    @Test
    void theNextLobby() {
        assertEquals(new LobbyBook.Next("bedwarslobby", 5), book.next("lobby").orElseThrow());
        assertEquals("lobby", book.next("swlobby").orElseThrow().lobby());
        PLACES.lobbies().forEach((lobby, places) -> places.forEach(p -> book.tick(lobby, Optional.of(p.center()))));
        assertTrue(book.done());
        assertTrue(book.next("lobby").isEmpty());
    }

    @Test
    void savesAndRestores() {
        IntStream.of(3, 1).forEach(i -> book.tick("lobby", at("lobby", i)));
        book.tick("swlobby", nowhere(0));
        assertEquals("2026;lobby:1,3:|swlobby::1000/60/1000", book.save());
        assertEquals(book.save(), LobbyBook.restore(PLACES, book.save()).save());
        book.all();
        assertTrue(LobbyBook.restore(PLACES, book.save()).done());
        for (String bad : List.of("", "damaged", "2025;all", "2026;lobby:41:", "2026;lobby:0:", "2026;lobby:x:", "2026;lobby:1",
                "2026;lobby:1:5/5", "2026;|")) {
            var fresh = LobbyBook.restore(PLACES, bad);
            assertEquals(40, fresh.missing("lobby").size(), bad);
            assertEquals("2026;", fresh.save(), bad);
        }
    }

    @Test
    void januaryBelongsToTheWinterBefore() {
        assertEquals(2026, LobbyHunt.winter(() -> Instant.parse("2026-12-01T00:00:00Z")));
        assertEquals(2026, LobbyHunt.winter(() -> Instant.parse("2027-01-09T00:00:00Z")));
        assertEquals(2027, LobbyHunt.winter(() -> Instant.parse("2027-12-01T00:00:00Z")));
    }
}
