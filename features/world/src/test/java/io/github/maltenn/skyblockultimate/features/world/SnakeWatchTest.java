package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.SnakeWatch.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class SnakeWatchTest {
    private static final String STONE = "minecraft:stone", AIR = "minecraft:air";
    private final SnakeWatch watch = new SnakeWatch();
    private static Vec3 p(int x) { return new Vec3(x, 64, 0); }

    private void change(int x, String from, String to, long at) {
        watch.change(new BlockChanged(from, to, p(x), at), p(0));
    }

    @Test
    void crawlKeepsOrderAndOriginals() {
        change(1, STONE, LAPIS, 0);
        change(2, "dirt", LAPIS, 100);
        change(1, LAPIS, GLASS, 101);
        change(3, STONE, LAPIS, 200);
        change(2, LAPIS, GLASS, 201);
        change(1, GLASS, STONE, 202);
        assertEquals(1, watch.snakes.size());
        var s = watch.snakes.getFirst();
        assertEquals(p(3), s.head());
        assertEquals(p(2), s.tail());
        assertEquals(2, s.size());
        assertEquals(GLASS, watch.body);
        change(2, GLASS, STONE, 203);
        assertEquals(2, s.size());
        change(2, STONE, "dirt", 204);
        assertEquals(1, s.size());
        change(3, LAPIS, AIR, 205);
        assertTrue(watch.snakes.isEmpty());
    }

    @Test
    void diagonalAndMovingPreference() {
        change(0, STONE, LAPIS, 0);
        change(1, STONE, LAPIS, 100);
        var first = watch.snakes.getFirst();
        first.settle(400);
        change(4, STONE, LAPIS, 400);
        change(3, STONE, LAPIS, 500);
        change(2, STONE, LAPIS, 600);
        assertEquals(2, watch.snakes.size());
        assertEquals(p(1), first.head());
        var diagonal = p(2).add(1, 1, 1);
        watch.change(new BlockChanged(STONE, LAPIS, diagonal, 700), p(0));
        assertEquals(diagonal, watch.snakes.getLast().head());
        change(40, STONE, LAPIS, 800);
        assertEquals(2, watch.snakes.size());
    }

    @Test
    void oversizedChainDropsAndReleasesItsIndex() {
        for (int i = 0; i < 65; i++) {
            int row = i / 10;
            Vec3 point = p(row % 2 == 0 ? i % 10 : 9 - i % 10).add(0, 0, row);
            watch.change(new BlockChanged(STONE, LAPIS, point, i), p(0));
        }
        assertTrue(watch.snakes.isEmpty());
        change(0, STONE, LAPIS, 100);
        assertEquals(1, watch.snakes.size());
    }

    @Test
    void invalidLinkDropsWholeChain() {
        for (int i = 0; i <= 4; i++) change(i, STONE, LAPIS, i);
        for (int i = 1; i <= 3; i++) change(i, LAPIS, AIR, 10 + i);
        assertTrue(watch.snakes.isEmpty());
        change(0, STONE, LAPIS, 20);
        assertEquals(1, watch.snakes.size());
    }

    @Test
    void echoesCancelOrExpireAndLearningIsBounded() {
        change(0, STONE, LAPIS, 0);
        change(1, STONE, LAPIS, 100);
        watch.click(p(1), 110, false);
        change(1, LAPIS, AIR, 200);
        change(1, AIR, LAPIS, 300);
        watch.expire(600, p(0));
        var s = watch.snakes.getFirst();
        assertEquals(2, s.size());
        watch.click(p(1), 610, true);
        change(1, LAPIS, STONE, 620);
        watch.expire(919, p(0));
        assertEquals(2, s.size());
        watch.expire(920, p(0));
        assertEquals(1, s.size());
        for (int i = 0; i < 5; i++) {
            change(i, LAPIS, "body" + i, 1000 + i);
            change(i + 1, STONE, LAPIS, 1001 + i);
        }
        assertEquals("body3", watch.body);
        assertEquals(6, watch.ids.size());
    }

    @Test
    void scanSeedsHeadAndRequiresContinuousAbsenceInRange() {
        watch.scan(List.of(new BlockSeen(LAPIS, p(1), BlockSeen.Holder.PLACED, OptionalInt.empty())), p(0), 0);
        var s = watch.snakes.getFirst();
        assertTrue(s.seenOnly);
        change(2, STONE, LAPIS, 100);
        assertFalse(s.seenOnly);
        assertEquals(p(1), s.tail());
        change(1, LAPIS, GLASS, 110);
        change(1, GLASS, STONE, 120);
        assertEquals(1, s.size());
        watch.scan(List.of(), p(0), 200);
        watch.scan(List.of(), p(30), 1200);
        watch.scan(List.of(), p(0), 1300);
        watch.scan(List.of(), p(0), 2299);
        assertEquals(1, watch.snakes.size());
        watch.scan(List.of(), p(0), 2300);
        assertTrue(watch.snakes.isEmpty());
    }
}
