package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class IncomingSharesTest {
    private final IncomingShares book = new IncomingShares(30);

    private void add(String sender, int x, long now) {
        book.add("hub", sender, Channel.PARTY, x, 64, 0, "", now, null, false);
    }

    @Test
    void newestFirstReplacementExpiryAndArrival() {
        add("Alice", 10, 0);
        add("Bob", 20, 1);
        add("Alice", 30, 2);
        assertEquals(2, book.size());
        var rows = book.rows("hub", Optional.of(new Vec3(0, 64, 0)), 10, 1);
        assertEquals(1, rows.size());
        assertEquals("Alice", rows.getFirst().sender());
        assertEquals(30L, rows.getFirst().distance().orElseThrow());
        assertTrue(book.newest("garden").isEmpty());
        book.kept(book.newest("hub").orElseThrow());
        assertEquals("Bob", book.newest("hub").orElseThrow().sender());
        book.reached("Alice", 10, 64, 0);
        assertEquals(2, book.size());
        book.reached("Alice", 30, 64, 0);
        assertEquals(1, book.size());
        book.expire(30_001);
        assertEquals(0, book.size());
        add("Alice", 5, 40_000);
        book.clearIsland();
        assertEquals(0, book.size());
    }

    @Test
    void directions() {
        int[][] offsets = {{0,-1}, {1,-1}, {1,0}, {1,1}, {0,1}, {-1,1}, {-1,0}, {-1,-1}};
        String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        for (int i = 0; i < offsets.length; i++)
            assertEquals(names[i], IncomingShares.compass(offsets[i][0], offsets[i][1]));
    }

    @Test
    void echoWindowAndDiana() {
        var pending = new IncomingShares.Pending("here", "party", 1, 2, 3, 0);
        book.add("hub", "Me", Channel.PARTY, 1, 2, 3, "", 14999, pending, false);
        assertEquals(0, book.size());
        book.add("hub", "Me", Channel.PARTY, 1, 2, 3, "", 15001, pending, false);
        book.add("hub", "Alice", Channel.PARTY, 5, 2, 3, "Minos Inquisitor", 15002, null, true);
        assertEquals(1, book.size());
        book.add("hub", "Alice", Channel.PARTY, 5, 2, 3, "Minos Inquisitor", 15003, null, false);
        assertEquals(2, book.size());
    }
}
