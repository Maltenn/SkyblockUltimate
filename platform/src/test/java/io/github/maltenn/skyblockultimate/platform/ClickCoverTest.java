package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ClickFaces;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ClickCoverTest {
    private static final Vec3 CORNER = new Vec3(0, 0, 0);
    private static final Box BLOCK = Box.block(0, 0, 0);
    private static final Vec3 ABOVE = new Vec3(.5, 3, .5);
    /** Its bottom rests on the block, so its shadow starts right at its foot. */
    private static final Box LEFT = new Box(new Vec3(-1, 1, -1), new Vec3(.3, 1.001, 2));

    private static Optional<ClickFaces> read(Vec3 eye, double reach, List<Box> bodies, List<Box> walls) {
        return ClickCover.read(eye, CORNER, BLOCK, reach, bodies, () -> walls);
    }

    @Test void wallsAreNotLookedUpUnlessABodyHidesSomethingWithinReach() {
        for (var bodies : List.of(List.<Box>of(), List.of(Box.block(1, 1, 0)), List.of(Box.block(0, -1, 0))))
            assertTrue(ClickCover.read(ABOVE, CORNER, BLOCK, 5, bodies, () -> fail("asked")).isEmpty());
        assertTrue(ClickCover.read(ABOVE, CORNER, BLOCK, 1.99, List.of(LEFT), () -> fail("asked")).isEmpty());
    }

    @Test void theEdgeStandsWhereTheShadowEnds() {
        var result = read(ABOVE, 5, List.of(LEFT), List.of()).orElseThrow();
        assertEquals(10_000, result.inView());
        assertEquals(7000, result.open(), 5);
        assertEquals(1, result.patches().size());
        double edge = result.patches().getFirst().stream().mapToDouble(Vec3::x).min().orElseThrow();
        assertEquals(.3, edge, 1e-3);
        assertTrue(result.patches().getFirst().stream().allMatch(p -> p.y() == 1.004));
    }

    @Test void insideTheBodyNothingIsLeft() {
        var eye = new Vec3(-2, 2, -2);
        var result = read(eye, 6, List.of(Box.around(eye.add(0, -.5, 0), 1, 1)), List.of(Box.block(-1, 0, 0))).orElseThrow();
        assertEquals(0, result.open());
        assertTrue(result.inView() > 10_000 && result.inView() < 30_000, "the neighbour buries the west side");
        assertTrue(result.patches().isEmpty());
    }

    @Test void aBodyBehindAWallChangesNothing() {
        assertTrue(read(ABOVE, 5, List.of(LEFT), List.of(new Box(new Vec3(-1, 1, -1), new Vec3(.31, 1.5, 2)))).isEmpty());
    }

    @Test void theReachIsRound() {
        // The top is two blocks below the eyes: at 2.05 only a circle of .45 around the middle is in reach.
        var result = read(ABOVE, 2.05, List.of(new Box(new Vec3(.5, 1, -1), new Vec3(2, 1.001, 2))), List.of()).orElseThrow();
        double circle = Math.PI * (2.05 * 2.05 - 4) * 10_000;
        assertEquals(circle, result.inView(), circle * .01);
        assertEquals(circle / 2, result.open(), circle * .01);
    }

    @Test void aLowBlockIsCutAtItsOwnHeight() {
        var path = new Box(CORNER, new Vec3(1, .9375, 1));
        var result = ClickCover.read(ABOVE, CORNER, path, 5, List.of(LEFT), List::of).orElseThrow();
        assertEquals(.9415, result.patches().getFirst().getFirst().y(), 1e-9);
    }

    /** What is drawn is exactly what a ray from the eyes reaches. */
    @Test void agreesWithRays() {
        var random = new Random(7);
        int cases = 0, drawn = 0;
        for (int n = 0; n < 800; n++) {
            var eye = new Vec3(random.nextDouble(-3, 4), random.nextDouble(-1, 4), random.nextDouble(-3, 4));
            if (BLOCK.grow(.05).contains(eye)) continue;
            var bodies = List.of(Box.around(new Vec3(random.nextDouble(-2, 3), random.nextDouble(-1, 2), random.nextDouble(-2, 3)), .7, 1.9));
            var walls = List.of(Box.block(1, 0, 0), Box.block(random.nextInt(-1, 2), 1, 1));
            var result = read(eye, 4.5, bodies, walls).orElse(null);
            if (result == null) continue;
            cases++;
            for (int i = 0; i < 200; i++) {
                int axis = random.nextInt(3), sign = random.nextBoolean() ? 1 : 0;
                double u = random.nextDouble(), v = random.nextDouble();
                Vec3 at = axis == 0 ? new Vec3(sign, u, v) : axis == 1 ? new Vec3(u, sign, v) : new Vec3(u, v, sign);
                double off = sign == 1 ? .004 : -.004;
                Vec3 on = axis == 0 ? at.add(off, 0, 0) : axis == 1 ? at.add(0, off, 0) : at.add(0, 0, off);
                double facing = axis == 0 ? eye.x() - at.x() : axis == 1 ? eye.y() - at.y() : eye.z() - at.z();
                boolean clear = facing * off > 0 && eye.distanceTo(at) < 4.5 && bodies.stream().noneMatch(b -> crosses(eye, at, b, 0))
                        && walls.stream().noneMatch(b -> crosses(eye, at, b, 0));
                boolean near = bodies.stream().anyMatch(b -> crosses(eye, at, b, .01) != crosses(eye, at, b, -.01))
                        || walls.stream().anyMatch(b -> crosses(eye, at, b, .01) != crosses(eye, at, b, -.01))
                        || Math.abs(eye.distanceTo(at) - 4.5) < .05;
                if (near) continue;
                long parts = result.patches().stream().filter(p -> holds(p, on, axis)).count();
                assertEquals(clear ? 1 : 0, parts, () -> eye + " to " + at);
                if (clear) drawn++;
            }
        }
        assertTrue(cases > 50 && drawn > 500, cases + " " + drawn);
    }

    private static boolean holds(List<Vec3> part, Vec3 p, int axis) {
        if (Math.abs(axis(part.getFirst(), axis) - axis(p, axis)) > 1e-6) return false;
        int u = axis == 0 ? 1 : 0, v = axis == 2 ? 1 : 2;
        for (int i = 0; i < part.size(); i++) {
            Vec3 a = part.get(i), b = part.get((i + 1) % part.size());
            if ((axis(b, u) - axis(a, u)) * (axis(p, v) - axis(a, v)) - (axis(b, v) - axis(a, v)) * (axis(p, u) - axis(a, u)) < 0) return false;
        }
        return true;
    }

    private static boolean crosses(Vec3 eye, Vec3 end, Box box, double grow) {
        double enter = 0, exit = 1 - 1e-9;
        for (int axis = 0; axis < 3; axis++) {
            double from = axis(eye, axis), delta = axis(end, axis) - from;
            double a = (axis(box.min(), axis) - grow - from) / delta, b = (axis(box.max(), axis) + grow - from) / delta;
            enter = Math.max(enter, Math.min(a, b));
            exit = Math.min(exit, Math.max(a, b));
        }
        return enter < exit;
    }

    private static double axis(Vec3 p, int axis) { return axis == 0 ? p.x() : axis == 1 ? p.y() : p.z(); }
}
