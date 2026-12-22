package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Set;

/** Confirmed cells only. The frame stays null until the orientation is unambiguous. */
public record RoomInfo(String name, String type, String shape, Set<Integer> cells, RoomFrame frame) {
    public RoomInfo {
        cells = Set.copyOf(cells);
    }
}
