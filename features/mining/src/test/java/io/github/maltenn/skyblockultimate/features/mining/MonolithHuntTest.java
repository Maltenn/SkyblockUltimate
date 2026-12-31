package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MonolithHuntTest {
    private final Vec3 p = new Vec3(2000, 0, 2000);
    private final MonolithHunt hunt = new MonolithHunt("A|2000|0|2000");
    private final MonolithSpots.Spot spot = hunt.book.at(p);

    { hunt.book.spots.removeIf(MonolithSpots.Spot::bundled); }

    private void read(int count, double eyes, double distance) {
        var blocks = IntStream.range(0, count).mapToObj(i -> new TargetBlock("stone",
                p.add(i % 3 - 1, -1, i / 3 - 1))).toList();
        hunt.read(p.add(distance, 0, 0), eyes, spot, count < 0 ? Optional.empty()
                : Optional.of(new BlockCube(p, blocks)), List.of(), "Test", 0);
    }

    @Test void floorAndExpiry() {
        read(-1, 2, 0);
        read(0, 2, 0);
        read(5, 2, 5);
        read(6, -1, 5);
        assertTrue(hunt.checked.isEmpty());
        read(6, 1, 5);
        hunt.expire(59999, 1);
        assertEquals(1, hunt.checked.size());
        hunt.expire(60000, 1);
        assertTrue(hunt.checked.isEmpty());
        read(1, 0, 4);
        assertEquals(1, hunt.checked.size());
        hunt.find(p, "", 1);
        assertTrue(hunt.checked.isEmpty());
        assertTrue(hunt.hunting(60000, 1));
        assertFalse(hunt.hunting(60001, 1));
    }

    @Test void realCells() {
        for (int i = 0; i <= 3; i++) {
            Vec3 q = p.add(i, i, i);
            hunt.read(p, 1, spot, Optional.empty(), List.of(new VisibleBlock(MonolithHunt.EGG, q, 1, 0),
                    new VisibleBlock(MonolithHunt.EGG, p.add(10, 0, 0), 1, 0)), "Test", 5);
            assertEquals(2, hunt.eggs.size());
            assertEquals(i <= 2, spot.equals(hunt.eggs.get(q)));
        }
        assertEquals("Test 2", hunt.book.at(p.add(3, 3, 3)).place());
        hunt.find(p, "", 6);
        assertEquals(1, hunt.eggs.size());
        read(1, 2, 1);
        assertTrue(hunt.eggs.isEmpty());
        assertTrue(hunt.checked.containsKey(spot));
    }

    @Test void orderAndRotation() {
        var b = hunt.book.learn(p.add(6, 0, 0), "B");
        Vec3 mid = p.add(3, 0, 0);
        assertEquals(spot, hunt.next(mid));
        assertEquals(spot, hunt.scan(mid));
        assertEquals(b, hunt.scan(mid));
        assertNull(hunt.scan(p.add(40, 0, 0)));
        hunt.checked.put(b, 1L);
        hunt.checked.put(spot, 2L);
        assertEquals(b, hunt.next(mid));
    }

    /** Live capture 2026-12-31: the place changed 213 times in 22 minutes, and back 50 times. */
    @Test void onePlaceStaysUntilItIsCheckedOrFarOff() {
        var b = hunt.book.learn(p.add(60, 0, 0), "B");
        assertEquals(spot, hunt.next(p.add(28, 0, 0)));
        assertEquals(spot, hunt.next(p.add(35, 0, 0)), "a little nearer to the other");
        assertEquals(spot, hunt.unchecked(p.add(35, 0, 0)).getFirst(), "and its mark stays");
        assertEquals(b, hunt.next(p.add(50, 0, 0)));
        assertEquals(b, hunt.next(p.add(28, 0, 0)));
        hunt.checked.put(b, 1L);
        assertEquals(spot, hunt.next(p.add(58, 0, 0)));
    }

    @Test void savedAndConfirmed() {
        hunt.touch(p.add(8, 0, 0), 10);
        assertNull(hunt.find(p, "Test", 3011));
        hunt.touch(p.add(8, 0, 0), 10);
        assertEquals("Test", hunt.find(p, "Test", 3010).place());
        for (int i = 0; i < 50; i++) hunt.book.learn(p.add(20 + 4 * i, 0, 0), "Test");
        String saved = hunt.book.save();
        assertEquals(40, hunt.book.spots.size());
        assertEquals(saved, new MonolithSpots("bad;X|a|b|c;" + saved).save());
    }
}
