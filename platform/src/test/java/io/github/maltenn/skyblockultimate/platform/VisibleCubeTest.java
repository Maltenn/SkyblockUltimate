package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class VisibleCubeTest {
    @Test
    void occludedBlocksAndBorderStayPrivate() {
        var corner = new Vec3(5, 0, 0);
        var cube = VisibleCube.cube(EYE, corner, 1, 1, (x,y,z) -> x == 3 ? AIR : METAL,
                end -> false).orElseThrow();
        assertTrue(cube.visible().isEmpty());
        var single = VisibleCube.cube(EYE, corner, -1, -2, (x,y,z) -> x == 5 ? METAL : AIR,
                end -> true).orElseThrow();
        assertEquals(1, single.visible().size());
        assertEquals(corner, single.visible().getFirst().position());
        assertTrue(VisibleCube.cube(EYE, corner, 3, 2, (x,y,z) -> null, end -> true).isEmpty());
    }

    @Test
    void exposedOreBehindWallChangesNothing() {
        assertEquals(scanBehindWall(false, AIR), scanBehindWall(false, METAL));
    }

    @Test
    void buriedOreChangesNothing() {
        var rock = new VisibleCube.Cell("rock", false);
        assertEquals(scanBehindWall(true, rock), scanBehindWall(true, METAL));
    }

    private static BlockCube scanBehindWall(
            boolean buried, VisibleCube.Cell pocket) {
        var wall = new VisibleCube.Cell("rock", false);
        var cube = VisibleCube.cube(EYE, new Vec3(3, 0, 0), 2, 2, (x, y, z) -> {
            if (x == 4 && y == 0 && z == 0) return pocket;
            return x == 2 || (buried && x > 2) ? wall : AIR;
        }, end -> end.x() < 2).orElseThrow();
        assertEquals(25, cube.visible().size());
        return cube;
    }

    @Test
    void nearestFirstAndNonSolidNeighboursAreNotNecessarilyAir() {
        var corner = new Vec3(5, 0, 0);
        var eye = new Vec3(12, .5, .5);
        var cube = VisibleCube.cube(eye, corner, 1, 1, (x,y,z) ->
                y == 0 && z == 0 && (x == 4 || x == 6) ? METAL : AIR, end -> true).orElseThrow();
        assertEquals(List.of(6.0, 4.0), cube.visible().stream().map(b -> b.position().x()).toList());
        var glass = new VisibleCube.Cell("glass", true);
        var sealed = VisibleCube.cube(eye, corner, 0, 0, (x,y,z) -> glass, end -> true).orElseThrow();
        assertTrue(sealed.visible().isEmpty());
    }

    @Test
    void boundedEvenWhenEveryRayFails() {
        var reads = new AtomicInteger();
        var rays = new AtomicInteger();
        var cube = VisibleCube.cube(EYE, new Vec3(10, 10, 10), 10, 12, (x,y,z) -> {
            reads.incrementAndGet();
            return (x + y + z) % 2 == 0 ? METAL : AIR;
        }, end -> rays.incrementAndGet() < 0).orElseThrow();
        assertEquals(1331, reads.get());
        assertEquals(400, rays.get());
        assertTrue(cube.visible().isEmpty());
    }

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

    @Test
    void inSightCountsAroundAPlaceAndSaysWhenItCannotTell() {
        var place = new Vec3(10.5, .5, .5);
        VisibleCube.Lookup row = (x, y, z) -> x == 10 && y == 0 && Math.abs(z) <= 2 ? METAL : AIR;
        assertEquals(5, VisibleCube.inSight(EYE, place, 4, 20, row, end -> true).orElseThrow());
        assertEquals(3, VisibleCube.inSight(EYE, place, 4, 3, row, end -> true).orElseThrow(), "stops at enough");
        assertEquals(0, VisibleCube.inSight(EYE, place, 4, 3, row, end -> false).orElseThrow(), "behind a wall");
        assertEquals(0, VisibleCube.inSight(EYE, new Vec3(40.5, .5, .5), 4, 3, row, end -> true).orElseThrow());
        assertTrue(VisibleCube.inSight(EYE, place, 12, 3, (x, y, z) -> (x + y + z) % 2 == 0 ? METAL : AIR,
                end -> false).isEmpty(), "out of rays");
    }
}
