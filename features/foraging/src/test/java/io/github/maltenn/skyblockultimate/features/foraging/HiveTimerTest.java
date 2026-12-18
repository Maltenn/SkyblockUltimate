package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class HiveTimerTest {
    @Test void boundaries() {
        var timer = new HiveTimer(3_600_000, 20);
        var book = new HiveBook();
        var a = new Vec3(0, 0, 0);
        book.loot(a, true, 10);
        var hive = book.hives().getFirst();
        assertEquals(3_600_000, timer.refillMillis(false));
        assertEquals(2_880_000, timer.refillMillis(true));
        assertEquals(1, timer.remaining(hive, 2_880_009));
        assertEquals(0, timer.remaining(hive, 2_880_010));
        assertEquals(0, timer.remaining(book.queenBee(11).orElseThrow(), 11));
    }
}
