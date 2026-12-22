package io.github.maltenn.skyblockultimate.platform;

import static io.github.maltenn.skyblockultimate.platform.FaceWalk.Cell.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class FaceWalkTest {
    private static final Vec3 START = new Vec3(0, 0, 0);
    private static final Vec3 EYES = new Vec3(2, .5, -3);
    private static final Vec3 POST = new Vec3(1, 0, -2);
    private static final Vec3 FIRST = START.add(0, 0, -1);

    @Test
    void wallStartsAtAimThenNearestAndNeverLeavesPlane() {
        var plane = FaceWalk.read(EYES, "stone", START, "north", 241, p -> {
            assertTrue(p.z() == 0 || p.z() == -1);
            if (p.z() == -1) return AIR;
            return Math.abs(p.x()) <= 1 && Math.abs(p.y()) <= 1 ? SAME : OTHER;
        }, end -> {
            assertEquals(-.05, end.z(), 1e-8);
            return null;
        }, List.of()).orElseThrow();
        assertFalse(plane.partial());
        assertFalse(plane.covered());
        assertEquals(9, plane.cells().size());
        assertEquals(FIRST, plane.cells().getFirst());
        assertEquals(FIRST.add(1, 0, 0), plane.cells().get(1));
    }

    @Test
    void mismatchedStateOccupiedFrontAndDiagonalDoNotJoin() {
        var plane = FaceWalk.read(EYES, "stairs", START, "up", 241, p -> {
            if (p.y() == 1) return p.x() == 1 ? OTHER : AIR;
            if (p.equals(START) || p.equals(new Vec3(1, 0, 0)) || p.equals(new Vec3(-1, 0, 1))) return SAME;
            return OTHER;
        }, end -> null, List.of()).orElseThrow();
        assertEquals(List.of(new Vec3(0, 1, 0)), plane.cells());
    }

    @Test
    void hiddenBridgeCannotChangeResultOrReachFarSide() {
        var bridge = new Vec3(1, 0, 0);
        var stone = FaceWalk.read(EYES, "stone", START, "north", 241,
                p -> p.y() == 0 && p.z() == 0 && p.x() >= 0 && p.x() <= 2 ? SAME : AIR,
                end -> end.x() == 1.5 ? POST : null, List.of());
        var gap = FaceWalk.read(EYES, "stone", START, "north", 241,
                p -> p.equals(START) || p.equals(bridge.add(1, 0, 0)) ? SAME : AIR,
                end -> end.x() == 1.5 ? POST : null, List.of());
        assertEquals(List.of(FIRST), stone.orElseThrow().cells());
        assertEquals(stone, gap);
        assertTrue(stone.orElseThrow().covered());
    }

    @Test
    void stopsAtClampedCellLimit() {
        for (int max : List.of(0, 7, 300)) {
            var plane = FaceWalk.read(EYES, "stone", START, "east", max,
                    p -> p.x() == 0 ? SAME : AIR, end -> null, List.of()).orElseThrow();
            assertEquals(Math.clamp(max, 1, 256), plane.cells().size());
            assertTrue(plane.partial());
        }
    }

    @Test
    void narrowStripRunsOutOfRays() {
        int[] rays = {0};
        var plane = FaceWalk.read(EYES, "stone", START, "north", 241,
                p -> p.y() == 0 && p.z() == 0 ? SAME : AIR, end -> ++rays[0] <= 600 ? null : POST, List.of()).orElseThrow();
        assertEquals(600, rays[0]);
        assertTrue(plane.partial());
        assertTrue(plane.cells().size() < 241);
    }

    @Test
    void noPreviewForOccupiedUnloadedOrHiddenAim() {
        for (var cell : List.of(OTHER, UNLOADED)) {
            assertTrue(FaceWalk.read(EYES, "stone", START, "north", 241,
                    p -> p.equals(START) ? SAME : cell, end -> null, List.of()).isEmpty());
        }
        assertTrue(FaceWalk.read(EYES, "stone", START, "north", 241,
                p -> p.equals(START) ? SAME : AIR, end -> POST, List.of()).isEmpty());
    }

    @Test
    void aBlockStandingOnThePlaneEndsItInPlainSight() {
        var plane = FaceWalk.read(EYES, "stone", START, "north", 241,
                p -> p.z() == -1 ? AIR : p.y() == 0 && p.x() >= 0 && p.x() <= 2 ? SAME : OTHER,
                end -> end.x() == 1.5 ? new Vec3(1, 0, -1) : null, List.of()).orElseThrow();
        assertEquals(List.of(FIRST), plane.cells());
        assertFalse(plane.covered());
    }
}
