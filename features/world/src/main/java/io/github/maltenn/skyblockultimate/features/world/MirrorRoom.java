package io.github.maltenn.skyblockultimate.features.world;

import java.util.Optional;

enum MirrorRoom {
    LAVA_MAZE("lava_maze", "Lava Maze"),
    UPSIDE_DOWN("upside_down", "Upside Down"),
    TUBULATOR("tubulator", "Tubulator");

    private final String id, label;

    MirrorRoom(String id, String label) {
        this.id = id;
        this.label = label;
    }

    String id() { return id; }
    String label() { return label; }

    static Optional<MirrorRoom> of(String id) {
        for (var room : values()) if (room.id.equalsIgnoreCase(id)) return Optional.of(room);
        return Optional.empty();
    }
}
