package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.world.EggMeal.*;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class EggClockTest {
    static final long START = SkyblockCalendar.EPOCH_SECOND;
    static EggClock at(long seconds) { return EggClock.at(Instant.ofEpochSecond(START + seconds)); }

    @Test void spring() {
        assertNull(at(-1));
        assertNull(at(93 * 1200));
        int total = 0;
        for (var meal : values()) {
            assertEquals(0, at(0).lastSpawn(meal));
            long next = at(0).nextSpawn(meal);
            while (next != 0) {
                total++;
                assertEquals(next, at(next - START).lastSpawn(meal));
                assertEquals(meal.hour / 7 * 350 - 300, next % 1200);
                next = at(next - START).nextSpawn(meal);
            }
        }
        assertEquals(279, total);
        assertEquals(START + 350, at(350).lastSpawn(BREAKFAST));
        assertEquals(START + 1550, at(1550).lastSpawn(BRUNCH));
        assertEquals(START + 2750, at(350).nextSpawn(BREAKFAST));
    }
}
