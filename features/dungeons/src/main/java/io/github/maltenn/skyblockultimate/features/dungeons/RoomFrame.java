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

    static RoomFrame at(List<Vec3> corners, int degrees) {
        var p = corners.get(degrees / 90);
        return new RoomFrame((int) p.x(), (int) p.y(), (int) p.z(), degrees);
    }

    /**
     * The ways a room of this shape can lie on these cells, in degrees. An L has one, shown by the missing cell. A long room
     * has two and a square four, as in Skyblocker (Room.getPossibleDirections), and the blue clay tells which. Odin
     * (DungeonRoom.kt) looks for clay in single cells only and always takes the first way named here; nobody has settled
     * it live. Empty for cells that do not fit the shape.
     */
    static List<Integer> turns(String shape, Set<Integer> cells) {
        int west = 6, east = 0, north = 6, south = 0;
        for (int cell : cells) {
            west = Math.min(west, cell % 6);
            east = Math.max(east, cell % 6);
            north = Math.min(north, cell / 6);
            south = Math.max(south, cell / 6);
        }
        int wide = east - west + 1, deep = south - north + 1;
        if (shape.equals("L")) {
            if (wide != 2 || deep != 2) return List.of();
            var around = List.of(north * 6 + west, north * 6 + east, south * 6 + east, south * 6 + west);
            int missing = 0;
            while (cells.contains(around.get(missing))) if (++missing == 4) return List.of();
            return List.of((missing + 3) % 4 * 90);
        }
        if (cells.size() != wide * deep) return List.of();
        if (wide == deep) return wide <= 2 ? List.of(0, 90, 180, 270) : List.of();
        if (wide > 1 && deep > 1) return List.of();
        return wide > 1 ? List.of(0, 180) : List.of(90, 270);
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
