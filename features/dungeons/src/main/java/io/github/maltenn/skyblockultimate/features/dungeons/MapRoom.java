package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import java.util.List;

record MapRoom(List<Integer> tiles, Kind kind, State state, String puzzle) {
    int first() { return tiles.getFirst(); }
    boolean discovered() { return state != State.UNOPENED; }
    MapRoom label(String name) { return new MapRoom(tiles, kind, state, name); }
}
