package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

class BloodMotionTest {
    private final BloodMotion motion = new BloodMotion();
    private final Vec3 anchor = new Vec3(0, 64, 0);

    private HeadStand head(int id, double x) {
        return new HeadStand(id, Optional.empty(), "", anchor.add(x, 0, 0), OptionalLong.empty());
    }

    private void scan(long now, HeadStand... heads) {
        motion.update(List.of(heads), Optional.empty(), anchor, 10, now);
    }

    @Test
    void directionAndLanding() {
        scan(0, head(1, 2), head(2, 3), head(3, 12));
        scan(200, head(1, 2), head(2, 5));
        assertEquals(2, motion.tracks().size());
        var moving = motion.tracks().stream().filter(BloodMotion.Track::moving).toList();
        assertEquals(1, moving.size());
        assertEquals(anchor.add(9, 0, 0), moving.getFirst().predictedStop(6));
        scan(400, head(2, 5));
        assertNull(motion.firstArrival());
        scan(600, head(2, 5));
        assertEquals(600L, motion.firstArrival());
        assertEquals(2, motion.firstDistance());
        scan(5600);
        assertTrue(motion.tracks().isEmpty());
    }

    @Test
    void rejectsCrossingIntoRangeAndAppliesSmallerRadiusImmediately() {
        scan(0, head(1, 11), head(2, 9));
        scan(200, head(1, 8), head(2, 7));
        scan(400, head(1, 6), head(2, 5));
        assertEquals(1, motion.tracks().size());
        motion.restrict(8);
        assertTrue(motion.tracks().isEmpty());
        scan(600, head(1, 4), head(2, 3));
        assertTrue(motion.tracks().isEmpty());
        assertNull(motion.firstArrival());
    }

    @Test
    void wavesAndConversion() {
        scan(0, head(1, 1), head(2, 1));
        scan(100, head(1, 3), head(2, 1));
        scan(1200, head(2, 4));
        assertEquals(1200L, motion.firstArrival());
        motion.stopAccepting();
        scan(1300, head(3, 0));
        assertEquals(3, motion.laterDistance());
        assertEquals(2, motion.tracks().size());
    }
}
