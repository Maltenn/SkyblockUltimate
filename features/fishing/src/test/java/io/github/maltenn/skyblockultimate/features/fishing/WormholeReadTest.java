package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class WormholeReadTest {
    private final WormholeRead read = new WormholeRead();

    private int count() {
        int n = 0;
        for (var s : read.spots) if (s.confirmed) n++;
        return n;
    }

    private void circle(double x, long start) {
        for (int i = 0; i < 16; i++) {
            double angle = Math.TAU * i / 16;
            read.accept(new Vec3(x + 3 * Math.cos(angle), 64, 3 * Math.sin(angle)), start + i * 100);
        }
        read.update(start + 1500);
    }

    @Test
    void measuresBothArcsAndChecksSurface() {
        circle(0, 0);
        assertEquals(1, count());
        var s = java.util.Arrays.stream(read.spots).filter(p -> p.confirmed).findFirst().orElseThrow();
        assertEquals(0, s.centre.distanceTo(new Vec3(0, 64, 0)), .5);
        assertEquals(3, s.radius, .5);
        assertEquals(0, s.edge(new Vec3(1, 64, 0)));
        assertEquals(.25, s.edge(new Vec3(3.25, 67, 0)));
        assertEquals(1.5, s.edge(new Vec3(0, 64, 4.5)));
        assertEquals(Double.POSITIVE_INFINITY, s.edge(new Vec3(0, 68, 0)));
        read.accept(new Vec3(4, 66, 0), 1600);
        read.update(2000);
        assertEquals(new Vec3(0, 64, 0), s.centre);
        assertEquals(3, s.radius);
        for (int i = 2; i <= 10; i += 2) circle(0, i * 1000);
        read.update(12000);
        assertEquals(new Vec3(0, 64, 0), s.centre);
        assertEquals(3, s.radius);
    }

    @Test
    void lastNinetySixPointsReplaceOldExtremes() {
        read.accept(new Vec3(0, 64, 0), 0);
        read.accept(new Vec3(4, 64, 0), 10);
        for (int i = 1; i <= 96; i++) read.accept(new Vec3(i % 2 == 0 ? 2 : -2, 64, 0), i * 20);
        read.update(2000);
        assertEquals(1, count());
        for (var s : read.spots) if (s.confirmed) {
            assertEquals(new Vec3(0, 64, 0), s.centre);
            assertEquals(2, s.radius);
        }
    }

    @Test
    void minimumEvidence() {
        for (int i = 0; i < 7; i++) read.accept(new Vec3(0, 1, 0), i * 200);
        for (int i = 0; i < 11; i++) read.accept(new Vec3(12, 1, 0), 1200 + i * 50);
        read.update(1700);
        assertEquals(0, count());
        read.accept(new Vec3(0, 1, 0), 2200);
        read.accept(new Vec3(12, 1, 0), 2200);
        read.update(2200);
        assertEquals(2, count());
        read.update(6100);
        assertEquals(2, count());
        read.update(6200);
        assertEquals(0, count());
    }

    @Test
    void verticalSeparationAndOldestEviction() {
        for (int j = 0; j < 5; j++) {
            for (int i = 0; i < 8; i++) read.accept(new Vec3(0, j * 5, 0), j * 200 + 150 * i);
        }
        read.update(2000);
        assertEquals(4, count());
        for (var s : read.spots) assertTrue(s.centre.y() > 0);
    }
}
