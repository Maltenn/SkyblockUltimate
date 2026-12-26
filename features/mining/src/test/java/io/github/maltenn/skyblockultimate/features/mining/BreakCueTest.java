package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Digging;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class BreakCueTest {
    private final BreakCue cue = new BreakCue();
    private final Digging block = at(0, 1000);

    private static Digging at(int x, long since) {
        return new Digging(new TargetBlock("minecraft:stone", new Vec3(x, 64, 0)), since);
    }

    /** Milliseconds from the start to the first cue, or -1 when there is none by {@code until}. */
    private long first(Digging digging, long until, long ticks, double tps, long ping) {
        for (long now = digging.sinceMillis(); now <= until; now += 50) {
            if (cue.tick(now, digging, ticks, tps, ping)) return now - digging.sinceMillis();
        }
        return -1;
    }

    @Test
    void halfAPingAndTheTicksAtTheServersSpeed() {
        assertEquals(400, first(block, 3000, 6, 20, 200));
        assertEquals(700, first(at(1, 1000), 3000, 6, 10, 200));
        assertEquals(300, first(at(2, 1000), 3000, 6, 25, 0), "a server that catches up counts as 20");
    }

    @Test
    void theNextBlockStartsOver() {
        assertEquals(400, first(block, 1400, 6, 20, 200));
        assertFalse(cue.tick(1450, at(1, 1450), 6, 20, 200));
        assertFalse(cue.tick(1500, null, 0, 0, -1));
        assertEquals(400, first(at(1, 1550), 3000, 6, 20, 200));
    }

    @Test
    void nothingWithoutEveryNumber() {
        assertEquals(-1, first(block, 5000, 0, 20, 200));
        assertEquals(-1, first(at(1, 1000), 5000, 1, 20, 200));
        assertEquals(-1, first(at(2, 1000), 5000, 6, 0, 200));
        assertEquals(-1, first(at(3, 1000), 5000, 6, Double.NaN, 200));
        assertEquals(-1, first(at(4, 1000), 5000, 6, 20, -1));
    }

    @Test
    void aGapInTheNumbersSpoilsThisBlockOnly() {
        cue.tick(1000, block, 6, 20, 0);
        cue.tick(1050, block, 6, 0, 0);
        for (long now = 1100; now < 3000; now += 50) assertFalse(cue.tick(now, block, 6, 20, 0));
        assertEquals(300, first(at(1, 3000), 5000, 6, 20, 0));
    }

    @Test
    void aFreezeOfTheGameSpoilsIt() {
        cue.tick(1000, block, 6, 20, 0);
        assertFalse(cue.tick(1400, block, 6, 20, 0));
        assertFalse(cue.tick(1450, block, 6, 20, 0));
    }

    @Test
    void aSpeedThatChangesHalfwayCountsFromThen() {
        for (long now = 1000; now <= 1300; now += 50) assertFalse(cue.tick(now, block, 12, 20, 0));
        for (long now = 1350; now < 1450; now += 50) assertFalse(cue.tick(now, block, 6, 20, 0));
        assertTrue(cue.tick(1450, block, 6, 20, 0), "half of it in 300 ms, the other half in 150");
    }

    @Test
    void aBlockThatStaysTakesTheCueBack() {
        assertEquals(300, first(block, 3000, 6, 20, 0));
        for (long now = 1350; now <= 1800; now += 50) assertTrue(cue.tick(now, block, 6, 20, 0));
        for (long now = 1850; now <= 4000; now += 50) assertFalse(cue.tick(now, block, 6, 20, 0));
    }

    @Test
    void aHoldEndsWithANewSpeedUnlessABlastIsOnItsWay() {
        cue.hold(6000, false);
        assertEquals(-1, first(block, 2000, 6, 20, 0));
        cue.speedRead(2000);
        assertEquals(300, first(at(1, 2050), 4000, 6, 20, 0));
        cue.hold(6000, true);
        cue.speedRead(4100);
        assertEquals(-1, first(at(2, 4100), 5500, 6, 20, 0));
        assertEquals(300, first(at(3, 6000), 7000, 6, 20, 0));
    }
}
