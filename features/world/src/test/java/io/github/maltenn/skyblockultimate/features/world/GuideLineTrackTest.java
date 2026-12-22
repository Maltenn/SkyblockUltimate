package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.GuideLineInput.Target;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class GuideLineTrackTest {
    private final GuideLineTrack track = new GuideLineTrack(new Target(3, OptionalInt.empty(), 0, ""), 0);

    @Test
    void centreAndColumn() {
        Vec3 feet = new Vec3(.5, 4.5, .5);
        assertEquals(3, track.distance(feet));
        assertEquals(5, new GuideLineTrack(new Target(3, OptionalInt.of(0), 0, ""), 0).distance(feet));
        assertFalse(track.reached(3.0001, 3));
        assertTrue(track.reached(3, 3));
        assertFalse(track.reached(5, 3));
        assertFalse(track.reached(2, 3));
        assertFalse(track.reached(5.0001, 3));
        assertTrue(track.reached(2, 3));
    }

    @Test
    void rollingSpeed() {
        for (int i = 0; i <= 8; i++) track.sample(48 - i, i * 500L);
        assertEquals(20, track.eta(40));
        for (int i = 9; i <= 14; i++) track.sample(40, i * 500L);
        assertEquals(-1, track.eta(40));
        track.sample(42, 7500);
        assertEquals(-1, track.eta(42));
        track.sample(242, 8000);
        track.sample(240, 8500);
        assertEquals(60, track.eta(240));
        track.sample(40, 9000);
        assertEquals(-1, track.eta(40));
        track.sample(39, 9000);
        assertEquals(-1, track.eta(39));
    }
}
