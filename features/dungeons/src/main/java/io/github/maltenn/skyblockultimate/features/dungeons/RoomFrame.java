package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** Origin at the clay block, including Y. Clockwise from NW (0), NE (90), SE (180), SW (270). */
public record RoomFrame(int x, int top, int z, int degrees) {
    static List<Vec3> corners(Set<Integer> cells, int top) {
        int west = Integer.MAX_VALUE, east = Integer.MIN_VALUE;
        int north = Integer.MAX_VALUE, south = Integer.MIN_VALUE;
        for (int cell : cells) {
            var p = RoomGrid.centre(cell, top);
            west = Math.min(west, (int) p.x() - 15);
            east = Math.max(east, (int) p.x() + 15);
            north = Math.min(north, (int) p.z() - 15);
            south = Math.max(south, (int) p.z() + 15);
        }
        return List.of(new Vec3(west, top, north), new Vec3(east, top, north),
                new Vec3(east, top, south), new Vec3(west, top, south));
    }

    static RoomFrame resolve(List<Vec3> corners, Set<Vec3> clay) {
        if (clay.size() != 1) return null;
        var p = clay.iterator().next();
        return new RoomFrame((int) p.x(), (int) p.y(), (int) p.z(), corners.indexOf(p) * 90);
    }

    public Vec3 toRelative(Vec3 world) {
        return rotate(world.add(-x, -top, -z), (360 - degrees) % 360);
    }

    public Vec3 toWorld(Vec3 local) {
        return rotate(local, degrees).add(x, top, z);
    }

    // 0 - x, not -x: a negative zero would make equal blocks compare as different.
    private static Vec3 rotate(Vec3 p, int angle) {
        return switch (angle) {
            case 0 -> p;
            case 90 -> new Vec3(0 - p.z(), p.y(), p.x());
            case 180 -> new Vec3(0 - p.x(), p.y(), 0 - p.z());
            case 270 -> new Vec3(p.z(), p.y(), 0 - p.x());
            default -> throw new IllegalArgumentException("Invalid rotation");
        };
    }
}
