package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class VisibleCubeTest {
    private static final Vec3 EYE = new Vec3(.5, .5, .5);
    private static final VisibleCube.Cell AIR = new VisibleCube.Cell(null, true);
    private static final VisibleCube.Cell STONE = new VisibleCube.Cell(null, false);
    private static final VisibleCube.Cell METAL = new VisibleCube.Cell("metal", false);

    @Test
    void includesHiddenNeighboursBeyondRadiusButOnlyExposesTheFrontBlock() {
        var reads = new AtomicInteger();
        var result = VisibleCube.read(EYE, 0, (x, y, z) -> {
            reads.incrementAndGet();
            if (x == -1 && y == 0 && z == 0) return METAL;
            return x == -2 && y >= 0 && z == 0 ? new VisibleCube.Cell("variant", false) : AIR;
        }, end -> {
            assertEquals(.01, end.x(), 1e-9);
            assertEquals(.5, end.y());
            return true;
        });
        assertEquals(125, reads.get());
        assertEquals(List.of(new VisibleBlock("metal", new Vec3(-1, 0, 0), 1, 2)), result);
    }

    @Test
    void blockedFaceSpendsNoRayAndWallHidesAnOtherwiseOpenBlock() {
        var rays = new AtomicInteger();
        var result = VisibleCube.read(EYE, 6, (x, y, z) -> {
            if (x == 2) return STONE;
            return y == 0 && z == 0 && (x == 3 || x == 5 || x == -2) ? METAL : AIR;
        }, end -> {
            rays.incrementAndGet();
            return end.x() < 2;
        });
        assertEquals(2, rays.get());
        assertEquals(List.of(new VisibleBlock("metal", new Vec3(-2, 0, 0), 0, 0)), result);
    }

    @Test
    void boundsBothSuccessfulAndFailedRays() {
        for (boolean pass : List.of(true, false)) {
            var reads = new AtomicInteger();
            var rays = new AtomicInteger();
            var result = VisibleCube.read(EYE, 30, (x, y, z) -> {
                reads.incrementAndGet();
                return (x + y + z) % 2 == 0 ? AIR : METAL;
            }, end -> {
                rays.incrementAndGet();
                return pass;
            });
            assertEquals(6859, reads.get());
            assertEquals(pass ? 200 : 400, rays.get());
            assertEquals(pass ? 200 : 0, result.size());
            var distances = result.stream().map(b -> b.position().add(.5, .5, .5).distanceTo(EYE)).toList();
            assertEquals(distances.stream().sorted().toList(), distances);
        }
    }
}
