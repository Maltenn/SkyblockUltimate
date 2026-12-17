package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import org.junit.jupiter.api.Test;

class BugTrailTest {
    private final Vec3 start = new Vec3(0, 64, 0);

    @Test void confirmOnceFollowAndExpire() {
        var trails = new BugTrail(3);
        assertTrue(trails.offer(start, 0).isEmpty());
        assertTrue(trails.offer(start.add(1.4, 0, 0), 900).isEmpty());
        assertTrue(trails.offer(start.add(2.8, 0, 0), 1900).isPresent());
        assertTrue(trails.offer(start.add(4, 0, 0), 2200).isEmpty());
        assertEquals(start.add(4, 0, 0), trails.confirmed(3699).getFirst().centre());
        assertTrue(trails.confirmed(3700).isEmpty());
        assertTrue(trails.empty());
    }

    @Test void separateAndUseSlidingWindow() {
        var trails = new BugTrail(3);
        trails.offer(start, 0);
        trails.offer(start, 1200);
        assertTrue(trails.offer(start, 2200).isEmpty());
        assertTrue(trails.offer(start.add(1.6, 0, 0), 2201).isEmpty());
        assertTrue(trails.offer(start, 2300).isPresent());
        trails.clear();
        assertTrue(trails.empty());
    }

    @Test void capTrailsAndOffers() {
        var trails = new BugTrail(1);
        for (int i = 0; i < 13; i++) trails.offer(start.add(i * 2, 0, 0), 0);
        assertEquals(12, trails.confirmed(0).size());
        assertEquals(2, trails.confirmed(0).getFirst().centre().x());
        trails.clear();
        for (int i = 0; i < 200; i++) trails.offer(start, i);
        assertTrue(trails.offer(start.add(5, 0, 0), 999).isEmpty());
        assertTrue(trails.offer(start.add(5, 0, 0), 1000).isPresent());
    }
}
