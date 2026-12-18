package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class ScrapClockTest {
    @Test
    void visit() {
        ScrapClock clock = new ScrapClock();
        assertTrue(clock.scrap(100).secondsSinceEntry().isEmpty());
        clock.enter(500);
        assertEquals(0, clock.elapsed(100));
        assertEquals(1, clock.elapsed(2400));
        clock.markBuffed();
        assertTrue(clock.buffed());
        assertEquals(new ScrapClock.Found(1, OptionalLong.of(2)), clock.scrap(2500));
        assertEquals(new ScrapClock.Found(2, OptionalLong.of(4)), clock.scrap(4500));
        assertEquals(new ScrapClock.Visit(5, 2, OptionalLong.of(2), true), clock.leave(5500));
        assertFalse(clock.inShaft());
        clock.enter(6000);
        assertFalse(clock.buffed());
        assertTrue(clock.leave(7000).firstScrapSeconds().isEmpty());
    }
}
