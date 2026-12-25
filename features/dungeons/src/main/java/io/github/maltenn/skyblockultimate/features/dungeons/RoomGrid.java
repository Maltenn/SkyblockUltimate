package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class RoomGrid {
    static int cell(Vec3 p) {
        int x = (int) Math.floor(p.x()) + 200, z = (int) Math.floor(p.z()) + 200;
        if (x < 0 || z < 0 || x >= 192 || z >= 192 || x % 32 == 31 || z % 32 == 31) return -1;
        return x / 32 + 6 * (z / 32);
    }

    /** Some secrets lie three blocks under the roof. */
    static boolean inside(Vec3 p, int top) {
        return p.y() < top;
    }

    static Vec3 centre(int cell, int y) {
        return new Vec3(-185 + cell % 6 * 32, y, -185 + cell / 6 * 32);
    }

    static List<Integer> neighbours(int cell) {
        var result = new ArrayList<Integer>(4);
        if (cell >= 6) result.add(cell - 6);
        if (cell % 6 < 5) result.add(cell + 1);
        if (cell < 30) result.add(cell + 6);
        if (cell % 6 > 0) result.add(cell - 1);
        return result;
    }
}
