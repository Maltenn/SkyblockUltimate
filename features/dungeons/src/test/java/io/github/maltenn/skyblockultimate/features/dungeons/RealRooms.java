package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** The four ways a puzzle room can stand in the world, for tests with its real places. */
final class RealRooms {
    static final int TOP = 100;

    private RealRooms() {
    }

    static List<RoomFrame> frames() {
        return Stream.of(0, 90, 180, 270).map(d -> new RoomFrame(-168 + 4 * d, TOP, 24 - 3 * d, d)).toList();
    }

    static RoomInfo info(String name, RoomFrame frame) {
        return new RoomInfo(name, "puzzle", "1x1", Set.of(0), frame);
    }

    static Vec3 at(RoomFrame frame, double x, double y, double z) {
        return PuzzleRoom.world(frame, x, y, z);
    }
}
