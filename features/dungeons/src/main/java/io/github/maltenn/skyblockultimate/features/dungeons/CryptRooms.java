package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Crypts still standing in the rooms the player has been in during one run. */
final class CryptRooms {
    /** Crypts that raise the score. */
    static final int ENOUGH = 5;

    private record Room(Set<Integer> cells, long left) {
        double distance(Vec3 feet) {
            return cells.stream().mapToDouble(cell -> {
                Vec3 centre = RoomGrid.centre(cell, 0);
                return Math.hypot(centre.x() - feet.x(), centre.z() - feet.z());
            }).min().orElse(Double.POSITIVE_INFINITY);
        }
    }

    private final Map<String, Room> rooms = new HashMap<>();
    private String here = "";
    /** Opened by the whole team, from the tab list. */
    private long opened = -1;

    void enter(String name, Set<Integer> cells, int crypts) {
        here = name;
        if (crypts > 0) rooms.putIfAbsent(name, new Room(cells, crypts));
    }

    void leave() {
        here = "";
    }

    /** Another connection: what the team opened meanwhile was not opened where we stand. */
    void pause() {
        here = "";
        opened = -1;
    }

    /** A crypt opened while the player is in a room with crypts was most likely one of them. */
    void opened(long total) {
        if (opened >= 0 && total > opened) {
            rooms.computeIfPresent(here, (name, room) -> new Room(room.cells, Math.max(0, room.left - (total - opened))));
        }
        opened = total;
    }

    boolean needed() {
        return opened >= 0 && opened < ENOUGH;
    }

    long here() {
        var room = rooms.get(here);
        return room == null ? 0 : room.left;
    }

    /** The nearest other room with crypts left. */
    Optional<String> next(Vec3 feet) {
        String best = null;
        double shortest = Double.POSITIVE_INFINITY;
        for (var entry : rooms.entrySet()) {
            if (entry.getValue().left == 0 || entry.getKey().equals(here)) continue;
            double distance = entry.getValue().distance(feet);
            if (distance < shortest) {
                shortest = distance;
                best = entry.getKey();
            }
        }
        return Optional.ofNullable(best);
    }

    long left(String name) {
        var room = rooms.get(name);
        return room == null ? 0 : room.left;
    }
}
