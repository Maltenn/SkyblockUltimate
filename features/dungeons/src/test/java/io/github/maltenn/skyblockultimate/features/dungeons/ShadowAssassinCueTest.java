package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ShadowAssassinCue.Decision.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BorderWarning;
import org.junit.jupiter.api.Test;

class ShadowAssassinCueTest {
    private final ShadowAssassinCue cue = new ShadowAssassinCue(0);

    private BorderWarning jump(long now) {
        return new BorderWarning(true, 10000, 0, now);
    }

    @Test void onlyDungeonInitializationWithMarker() {
        assertEquals(NOT_CUE, cue.accept(jump(4000), false, true, false, 32));
        assertEquals(NOT_CUE, cue.accept(new BorderWarning(false, 10000, -1, 4000), true, true, false, 32));
        assertEquals(NOT_CUE, cue.accept(new BorderWarning(true, 9999, 0, 4000), true, true, false, 32));
        assertEquals(0, cue.jumps());
    }

    @Test void graceAndResendsUseLastCountedTime() {
        assertEquals(JOINING, cue.accept(jump(2999), true, false, false, 32));
        assertEquals(ALERT, cue.accept(jump(3001), true, false, false, 32));
        assertEquals(RESEND, cue.accept(jump(4500), true, false, false, 32));
        assertEquals(ALERT, cue.accept(jump(4502), true, false, false, 32));
        assertEquals(2, cue.jumps());
    }

    @Test void bossUntilEndUnlessEnabled() {
        cue.enterBoss();
        assertEquals(BOSS, cue.accept(jump(4000), true, false, false, 32));
        assertEquals(ALERT, cue.accept(jump(4000), true, true, false, 32));
        cue.end();
        assertEquals(0, cue.jumps());
        assertEquals(ALERT, cue.accept(jump(4001), true, false, false, 32));
    }

    @Test void sightingsRespectDistanceAgeAndReset() {
        cue.sighting(3001, 32.01);
        assertFalse(cue.seen(4000, 32));
        assertTrue(cue.seen(4000, 33));
        cue.sighting(4000, 32);
        assertEquals(ALERT, cue.accept(jump(33999), true, false, true, 32));
        assertFalse(cue.seen(34001, 32));
        assertEquals(UNSEEN, cue.accept(jump(36000), true, false, true, 32));
        assertEquals(2, cue.jumps());
        cue.sighting(37000, 8);
        cue.join(37001);
        assertFalse(cue.seen(37002, 64));
        assertEquals(JOINING, cue.accept(jump(38000), true, false, false, 32));
    }
}
