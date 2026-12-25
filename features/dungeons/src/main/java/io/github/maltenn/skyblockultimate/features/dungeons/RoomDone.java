package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import java.util.ArrayDeque;
import java.util.Map;

/** A run's checks arrive before we know where the player is in that picture. */
final class RoomDone {
    private final State[] highest = new State[36];
    private final ArrayDeque<MapRoom> pending = new ArrayDeque<>();
    private int current = -1, last = -1;
    private long leftAt;

    void clearPosition() {
        current = last = -1;
        pending.clear();
    }

    void move(int tile, MapRoom here, long now) {
        if (tile == current) return;
        if (current >= 0 && (here == null || !here.tiles().contains(current))) {
            last = current;
            leftAt = now;
        }
        current = tile;
    }

    // Remember even silent checks, including those already present on a baseline.
    void observe(MapRoom room, State before) {
        State check = room.state();
        if (room.kind() == Kind.FAIRY || room.kind() == Kind.BLOOD || (check != State.WHITE && check != State.GREEN)) return;
        State seen = highest[room.first()];
        if (seen == State.GREEN || seen == check) return;
        highest[room.first()] = check;
        if (before == State.DISCOVERED || (before == State.WHITE && check == State.GREEN))
            pending.add(room);
    }

    MapRoom next(long now) {
        while (!pending.isEmpty()) {
            var room = pending.remove();
            if (room.tiles().contains(current) || (now - leftAt <= 2000 && room.tiles().contains(last)))
                return room;
        }
        return null;
    }

    static String name(MapRoom room, Map<Integer, String> names) {
        if (!room.puzzle().isBlank()) return room.puzzle();
        for (int tile : room.tiles()) {
            String name = names.get(tile);
            if (name != null && !name.isBlank()) return name;
        }
        return "";
    }

    static String line(State check, String name) {
        if (name.isEmpty()) return check == State.WHITE ? "Room cleared" : "All secrets found";
        return (check == State.WHITE ? "Room cleared · " : "All secrets · ") + name;
    }
}
