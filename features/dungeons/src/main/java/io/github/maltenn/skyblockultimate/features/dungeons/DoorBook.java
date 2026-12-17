package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Door;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Retain distant doors until another complete local scan can disprove them. */
final class DoorBook {
    static final int SCAN_RADIUS = 12; // platform/world/BlockScan.RADIUS
    static final int OPEN_NEAR = 8;
    static final int MAX_DOORS = 32;
    private final List<Door> known = new ArrayList<>();
    private Vec3 player;

    void update(List<Door> seen, Vec3 feet, boolean blocksOk) {
        player = feet;
        if (!blocksOk) return;
        known.removeIf(door -> covered(door) && seen.stream().noneMatch(door::overlaps));
        for (Door door : seen) {
            int index = 0;
            while (index < known.size() && !known.get(index).overlaps(door)) index++;
            if (index == known.size()) known.add(door);
            else if (door.volume() > known.get(index).volume()) known.set(index, door);
        }
        if (known.size() > MAX_DOORS) {
            known.sort(byDistance(feet));
            known.subList(MAX_DOORS, known.size()).clear();
        }
    }

    private boolean covered(Door door) {
        Vec3 min = door.box().min(), max = door.box().max();
        return inside(min.x(), max.x(), player.x()) && inside(min.y(), max.y(), player.y())
                && inside(min.z(), max.z(), player.z());
    }

    private static boolean inside(double min, double max, double feet) {
        double center = Math.floor(feet);
        int radius = SCAN_RADIUS - 1;
        return min >= center - radius && max - 1 <= center + radius;
    }

    void opened(Kind kind) {
        if (kind == Kind.BLOOD) {
            known.removeIf(door -> door.kind() == kind);
            return;
        }
        Door candidate = null;
        for (Door door : known) {
            if (door.kind() != kind || door.box().center().distanceTo(player) > OPEN_NEAR) continue;
            if (candidate != null) return;
            candidate = door;
        }
        if (candidate != null) known.remove(candidate);
    }

    List<Door> locked() {
        return List.copyOf(known);
    }

    Optional<Door> nearest(Vec3 feet) {
        return known.stream().min(byDistance(feet));
    }

    static Comparator<Door> byDistance(Vec3 feet) {
        return Comparator.comparingDouble(door -> door.box().center().distanceTo(feet));
    }
}
