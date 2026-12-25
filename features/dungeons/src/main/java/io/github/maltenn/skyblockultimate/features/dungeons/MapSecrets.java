package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.HashMap;
import java.util.Map;

/** Secrets found in the rooms the player has been in, as the action bar said while they were there. */
final class MapSecrets {
    record Count(int found, int total) {
        String text() { return found + "/" + total; }
    }

    /** The bar comes about twice a second, so for this long it may still speak of the room before. */
    static final long LATE = 1_500;
    private final Map<Integer, Count> rooms = new HashMap<>();
    private Map<Integer, Count> copy = Map.of();
    private int here = -1;
    private long since;
    private Count before;

    /** Rooms go by their first square. {@code bar} is null while the action bar shows no secrets. */
    boolean read(MapRoom room, Count bar, long now) {
        int next = room == null || !room.discovered() ? -1 : room.first();
        if (next != here) {
            here = next;
            since = now;
            before = bar;
        }
        if (here < 0 || bar == null || bar.found > bar.total || now - since < LATE && bar.equals(before)) return false;
        if (bar.equals(rooms.put(here, bar))) return false;
        copy = Map.copyOf(rooms);
        return true;
    }

    /** Not for a room with a green check, where everything is found. */
    String text(MapRoom room) {
        var count = rooms.get(room.first());
        return count == null || count.total == 0 || room.state() == MapColors.State.GREEN ? "" : count.text();
    }

    /** The same object until something changes. */
    Map<Integer, Count> rooms() { return copy; }
}
