package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class JerryClockTest {
    private final JerryClock clock = new JerryClock();

    @Test
    void elapsedSecondsAndEarlySpawn() {
        assertEquals(0, clock.remaining(0, 360));
        assertEquals(new JerryClock.Found("green", -1), clock.found("green", 0));
        assertEquals(360, clock.remaining(0, 360));
        assertEquals(1, clock.remaining(359999, 360));
        assertEquals(0, clock.remaining(360000, 360));
        assertEquals(300, clock.found("blue", 300000).gapSeconds());
        assertEquals(300, clock.cooldown(360, true));
        assertEquals(360, clock.cooldown(360, false));
        clock.found("purple", 330000);
        clock.found("golden", 1230000);
        assertEquals(300, clock.cooldown(360, true));
        var restored = JerryClock.load(clock.save());
        assertEquals(clock.save(), restored.save());
        for (String colour : JerryClock.COLOURS) assertEquals(1, restored.total(colour));
        assertEquals(300, restored.cooldown(360, true));
        assertEquals("golden", restored.lastColour());
    }

    @Test
    void learningRespectsSettingsAndSaveAge() {
        clock.found("blue", 0);
        clock.found("blue", 90000, 360, false);
        clock.found("blue", 210000, 100, true);
        var restored = JerryClock.load(clock.save());
        assertEquals(3, restored.total("blue"));
        restored.found("blue", 90000000, 100000, true);
        assertEquals(360, restored.cooldown(360, true));
    }

    @Test
    void corruptLabelsStartFresh() {
        for (String data : new String[]{"", "garbage", "v1;x;green;-1;-1;1;0;0;0"}) {
            assertEquals(clock.save(), JerryClock.load(data).save());
        }
    }
}
