package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class RoomFrameTest {
    @Test void allShapesAndOrientations() {
        check(Set.of(0), 30, 30);
        for (int n = 2; n <= 4; n++) {
            var east = new HashSet<Integer>();
            var south = new HashSet<Integer>();
            for (int i = 0; i < n; i++) {
                east.add(i);
                south.add(i * 6);
            }
            check(east, n * 32 - 2, 30);
            check(south, 30, n * 32 - 2);
        }
        var square = Set.of(0, 1, 6, 7);
        check(square, 62, 62);
        for (int missing : square) {
            var cells = new HashSet<>(square);
            cells.remove(missing);
            check(cells, 62, 62);
        }
    }

    @Test void theShapeNarrowsTheRotationAndOnlyAnLShowsIt() {
        // As Skyblocker's Room.getPossibleDirections: two for a long room, four for a square, one for an L.
        assertEquals(List.of(0, 180), RoomFrame.turns("1x3", Set.of(0, 1, 2)));
        assertEquals(List.of(90, 270), RoomFrame.turns("1x3", Set.of(0, 6, 12)));
        assertEquals(List.of(0, 90, 180, 270), RoomFrame.turns("2x2", Set.of(0, 1, 6, 7)));
        assertEquals(List.of(0, 90, 180, 270), RoomFrame.turns("1x1", Set.of(8)));
        assertEquals(List.of(0), RoomFrame.turns("L", Set.of(0, 6, 7)));
        assertEquals(List.of(90), RoomFrame.turns("L", Set.of(0, 1, 6)));
        assertEquals(List.of(180), RoomFrame.turns("L", Set.of(0, 1, 7)));
        assertEquals(List.of(270), RoomFrame.turns("L", Set.of(1, 6, 7)));
        assertEquals(new RoomFrame(-138, 90, -138, 180), RoomFrame.at(RoomFrame.corners(Set.of(0, 1, 7), 90), 180));
        assertEquals(List.of(), RoomFrame.turns("L", Set.of(0, 1, 2)));
        assertEquals(List.of(), RoomFrame.turns("1x3", Set.of(0, 1, 6)));
    }

    @Test
    void theOriginBlockIsEqualInEveryRotation() {
        // A saved mark is read back from whole numbers, so its zero is never negative.
        for (int degrees : new int[] {0, 90, 180, 270}) {
            assertEquals(new Vec3(0, 0, 0), new RoomFrame(-170, 90, -200, degrees).toRelative(new Vec3(-170, 90, -200)));
        }
    }

    private void check(Set<Integer> cells, int w, int h) {
        var corners = RoomFrame.corners(cells, 90);
        var expected = List.of(new Vec3(-198, 65, -197), new Vec3(-203 + w, 65, -198),
                new Vec3(-202 + w, 65, -203 + h), new Vec3(-197, 65, -202 + h));
        var rng = new Random(42);
        for (int i = 0; i < 4; i++) {
            var frame = RoomFrame.at(corners, i * 90);
            assertEquals(i * 90, frame.degrees());
            assertEquals(expected.get(i), frame.toWorld(new Vec3(2, -25, 3)));
            for (int j = 0; j < 50; j++) {
                var p = new Vec3(-200 + rng.nextInt(w * 4) / 4., 67.5, -200 + rng.nextInt(h * 4) / 4.);
                assertEquals(p, frame.toWorld(frame.toRelative(p)));
            }
        }
    }
}
