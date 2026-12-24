package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Door;
import java.util.stream.IntStream;

class DoorBookTest {
    private final DoorBook book = new DoorBook();
    private final Vec3 here = new Vec3(0, 64, 0);

    private Door door(int z) {
        return new Door(WITHER, new Box(here.add(-1, 0, z), here.add(2, 4, z + 1)));
    }

    @Test
    void removalNeedsCompleteReliableScan() {
        book.update(List.of(door(3)), here, true);
        book.update(List.of(), here.add(50, 0, 0), true);
        book.update(List.of(), here.add(0, 0, -9), true);
        book.update(List.of(), here, false);
        assertEquals(List.of(door(3)), book.locked());
        book.update(List.of(), here, true);
        assertTrue(book.locked().isEmpty());
    }

    @Test
    void chatNeedsOneNearbyCandidateExceptBlood() {
        book.update(List.of(door(3), door(6), new Door(BLOOD, door(-4).box()),
                new Door(BLOOD, door(-10).box())), here, true);
        book.opened(WITHER);
        assertEquals(4, book.locked().size());
        book.opened(BLOOD);
        assertEquals(List.of(door(3), door(6)), book.locked());
        book.update(book.locked(), here.add(0, 0, -4), true);
        book.opened(WITHER);
        assertEquals(List.of(door(6)), book.locked());
    }

    @Test
    void keepsLargerOverlap() {
        Door full = new Door(WITHER, new Box(here.add(-2, 0, 3), here.add(3, 4, 4)));
        for (Door d : List.of(door(3), full, door(3))) book.update(List.of(d), here, true);
        assertEquals(List.of(full), book.locked());
    }

    @Test
    void keepsClosest32() {
        book.update(IntStream.rangeClosed(0, 32).mapToObj(i -> door(64 - i * 2)).toList(), here, true);
        assertEquals(32, book.locked().size());
        assertFalse(book.locked().contains(door(64)));
        assertEquals(door(0), book.locked().stream().min(DoorBook.byDistance(here)).orElseThrow());
    }
}
