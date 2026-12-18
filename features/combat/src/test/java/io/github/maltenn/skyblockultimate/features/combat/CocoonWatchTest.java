package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class CocoonWatchTest {
    private final CocoonWatch watch = new CocoonWatch();
    private static final Vec3 ORIGIN = new Vec3(0, 64, 0);
    private static final Optional<Vec3> PLAYER = Optional.of(ORIGIN);
    private static final Set<String> KNOWN = Set.of("skin");

    private static HeadStand head(int id, double x, int ticks) {
        return new HeadStand(id, Optional.empty(), "skin", ORIGIN.add(x, 0, 0), OptionalLong.of(ticks));
    }

    private static Mob mob(String name, double x) {
        return new Mob(11, name, OptionalInt.empty(), OptionalLong.of(200), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(), ORIGIN.add(x, 0, 0), Optional.empty());
    }

    private CocoonWatch.Update guess(long until, HeadStand... heads) {
        return watch.update(List.of(heads), List.of(mob("Zombie", 0)), PLAYER, Set.of(), true, until, 100);
    }

    @Test
    void distinctCatchesOnly() {
        assertTrue(guess(0, head(1, 0, 1)).live().isEmpty());
        assertTrue(guess(200, head(1, 0, 1), head(2, 0, 21), head(3, 2.1, 5),
                new HeadStand(4, Optional.of("item"), "skin", ORIGIN, OptionalLong.of(1))).live().isEmpty());
        assertEquals(1, guess(200, head(5, 2, 20)).live().size());
        assertEquals("skin", watch.texture());
        guess(200, head(5, 2, 20));
        assertTrue(guess(200, head(6, 1, 3)).live().isEmpty());
        assertEquals(1, guess(300, head(7, 0, 2)).live().size());
        assertEquals(1, guess(0, head(8, 3, 100)).live().size());
        assertTrue(guess(400, new HeadStand(20, Optional.empty(), "decoy", ORIGIN, OptionalLong.of(1)))
                .live().isEmpty());
        assertEquals("skin", watch.texture());
        watch.others(false);
        assertTrue(guess(0, head(9, 0, 2)).live().isEmpty());
        watch.clear();
        watch.others(true);
        assertEquals("", watch.texture());
        assertTrue(guess(0, head(10, 1, 2)).live().isEmpty());
        assertTrue(guess(500, head(11, 1, 2), head(12, 0, 2)).live().isEmpty());
        assertEquals("", watch.texture());
    }

    private CocoonWatch.Update read(long now, List<Mob> mobs, HeadStand... heads) {
        return watch.update(List.of(heads), mobs, PLAYER, KNOWN, false, 0, now);
    }

    @Test
    void recentTagAndDelayedReturn() {
        read(0, List.of(mob("Zombie", 0)));
        var c = read(2000, List.of(), head(1, 1, 45)).live().getFirst();
        assertEquals("Zombie", c.name());
        assertTrue(read(7000, List.of(mob("Spider", 0))).ended().isEmpty());
        var end = read(8000, List.of(mob("Zombie", 4))).ended().getFirst();
        assertTrue(end.hatched());
        assertEquals(5000, end.lifetimeMillis());
        assertEquals("Mob", read(10001, List.of(), head(2, 4, 1)).live().getFirst().name());
    }

    @Test
    void goneAndClear() {
        read(0, List.of(mob("Zombie", 1)), head(1, 0, 1));
        read(5000, List.of(mob("Zombie", 3.1)));
        assertFalse(read(6001, List.of(mob("Zombie", 0))).ended().getFirst().hatched());
        read(7000, List.of(mob("Lord Jawbus", 0)), head(2, 0, 1));
        watch.clear();
        assertTrue(read(9000, List.of()).ended().isEmpty());
        assertEquals("Mob", read(9100, List.of(mob("Lord Jawbus", 0)), head(3, 0, 1)).live().getFirst().name());
    }

    @Test
    void boundedNearestFirst() {
        assertTrue(read(0, List.of(), head(1, 33, 1)).live().isEmpty());
        var live = read(1, List.of(), IntStream.range(0, 10).mapToObj(i -> head(i, 10 - i, 2))
                .toArray(HeadStand[]::new)).live();
        assertEquals(8, live.size());
        assertTrue(live.getFirst().position().x() < live.getLast().position().x());
    }
}
