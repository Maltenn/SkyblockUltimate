package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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

    /** Who asks for the room. */
    private static final Set<Id> DETECTION = Set.of(Id.of("dungeons.rooms"), Id.of("dungeons.room_marks"),
            Id.of("dungeons.rare_room"));

    /** The whole module, with the room left for the test to name. */
    static ModuleDescriptor[] withoutDetection() {
        return new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> !DETECTION.contains(f.id())).toList()))
                .toArray(ModuleDescriptor[]::new);
    }

    static Vec3 at(RoomFrame frame, double x, double y, double z) {
        return PuzzleRoom.world(frame, x, y, z);
    }

    /** A table in the test resources, beside its licence. */
    static List<String[]> table(String name) throws IOException {
        try (var in = RealRooms.class.getResourceAsStream("/puzzles/" + name + ".csv")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(row -> !row.startsWith("#")).map(row -> row.split(",")).toList();
        }
    }
}
