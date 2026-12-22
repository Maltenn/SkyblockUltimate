package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClickCoverTest {
    private static final Vec3 CORNER = new Vec3(0, 0, 0);
    private static final Vec3 ABOVE = new Vec3(.5, 3, .5);
    private static final Box LEFT = new Box(new Vec3(0, 1, 0), new Vec3(.5, 2, 1));
    private int rays;

    private boolean hit(Vec3 end, String face) {
        rays++;
        return true;
    }

    @Test void noRaysUnlessSomethingCoversACellWithinReach() {
        for (var bodies : List.of(List.<Box>of(), List.of(Box.block(1, 1, 0)), List.of(Box.block(0, -1, 0))))
            assertTrue(ClickCover.read(ABOVE, CORNER, 5, bodies, this::hit).isEmpty());
        assertTrue(ClickCover.read(ABOVE, CORNER, 1.99, List.of(LEFT), this::hit).isEmpty());
        assertEquals(0, rays);
    }

    @Test void halfTopMergesIntoOneRectangle() {
        var result = ClickCover.read(ABOVE, CORNER, 5, List.of(LEFT), (end, face) -> {
            assertEquals("up", face);
            assertTrue(end.y() < 1 && end.y() > .999);
            return hit(end, face);
        }).orElseThrow();
        assertEquals(64, rays);
        assertEquals(64, result.inView());
        assertEquals(32, result.open());
        assertEquals(List.of(new Box(new Vec3(.5, 1.004, 0), new Vec3(1, 1.004, 1))), result.patches());
    }

    @Test void twoBodiesLeaveAQuarter() {
        var back = new Box(new Vec3(0, 1, .5), new Vec3(1, 2, 1));
        var result = ClickCover.read(ABOVE, CORNER, 5, List.of(LEFT, back), this::hit).orElseThrow();
        assertEquals(16, result.open());
        assertEquals(List.of(new Box(new Vec3(.5, 1.004, 0), new Vec3(1, 1.004, .5))), result.patches());
    }

    @Test void wallAndNeighbourHideCellsEvenWhenTheEyeIsInsideTheBody() {
        var eye = new Vec3(-2, 2, -2);
        var result = ClickCover.read(eye, CORNER, 6, List.of(Box.around(eye.add(0, -.5, 0), 1, 1)),
                (end, face) -> {
                    rays++;
                    return switch (face) {
                        case "west" -> false;
                        case "up" -> end.x() < .5;
                        case "north" -> true;
                        default -> fail(face);
                    };
                }).orElseThrow();
        assertEquals(192, rays);
        assertEquals(96, result.inView());
        assertEquals(0, result.open());
        assertTrue(result.patches().isEmpty());
    }

    @Test void neighbourExcludesTheSideButLeavesTheOtherFace() {
        var eye = new Vec3(2, .5, 2);
        var lower = new Box(new Vec3(0, 0, 0), new Vec3(1.5, .5, 1.5));
        var result = ClickCover.read(eye, CORNER, 5, List.of(lower), (end, face) -> {
            rays++;
            return switch (face) {
                case "south" -> false;
                case "east" -> true;
                default -> fail(face);
            };
        }).orElseThrow();
        assertEquals(128, rays);
        assertEquals(64, result.inView());
        assertEquals(32, result.open());
        assertEquals(List.of(new Box(new Vec3(1.004, .5, 0), new Vec3(1.004, 1, 1))), result.patches());
    }

    @Test void hiddenCoverDoesNotChangeMarker() {
        assertTrue(ClickCover.read(ABOVE, CORNER, 5, List.of(LEFT), (end, face) -> end.x() > .5).isEmpty());
    }

    @Test void fragmentedPatchesTileOnlyTheOpenCells() {
        var result = ClickCover.read(ABOVE, CORNER, 5, List.of(LEFT),
                (end, face) -> end.z() < .3 || end.x() < .7 || end.z() > .8).orElseThrow();
        int area = 0;
        for (int i = 0; i < 64; i++) {
            var point = new Vec3((i % 8 + .5) / 8, 1.004, (i / 8 + .5) / 8);
            boolean free = point.x() > .5 && (point.z() < .3 || point.x() < .7 || point.z() > .8);
            assertEquals(free ? 1 : 0, result.patches().stream().filter(b -> b.contains(point)).count());
        }
        for (Box b : result.patches()) {
            area += (int) (64 * (b.max().x() - b.min().x()) * (b.max().z() - b.min().z()));
        }
        assertEquals(result.open(), area);
        assertEquals(32 + area, result.inView());
    }
}
