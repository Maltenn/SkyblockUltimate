package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** Coordinates from Odin WitherDragonsEnum.kt (BSD-3-Clause, notice in boss_places.LICENSE.txt), unverified live. */
enum DragonKind {
    RED("Red", 0xFF5555, 24, 30, 56, 62, new Vec3(27,14,59), new Vec3(32,22,59),
            new Box(new Vec3(14.5,13,45.5), new Vec3(39.5,28,70.5))),
    ORANGE("Orange", 0xFFAA00, 82, 88, 53, 59, new Vec3(85,14,56), new Vec3(80,23,56),
            new Box(new Vec3(72,8,47), new Vec3(102,28,77))),
    GREEN("Green", 0x55FF55, 23, 29, 91, 97, new Vec3(27,14,94), new Vec3(32,23,94),
            new Box(new Vec3(7,8,80), new Vec3(37,28,110))),
    BLUE("Blue", 0x55FFFF, 82, 88, 91, 97, new Vec3(84,14,94), new Vec3(79,23,94),
            new Box(new Vec3(71.5,16,82.5), new Vec3(96.5,26,107.5))),
    PURPLE("Purple", 0xAA00AA, 53, 59, 122, 128, new Vec3(56,14,125), new Vec3(56,22,120),
            new Box(new Vec3(45.5,13,113.5), new Vec3(68.5,23,136.5)));

    static final DragonKind[] ALL = values();
    /** Everyone goes to the first of these. */
    static final String TOGETHER = "red orange blue purple green";
    /** One team reads this from the left, the other from the right. */
    static final String SPLIT = "orange green red blue purple";
    /** Statues are several blocks tall and the sources name different blocks of the same column. */
    private static final int STATUE_REACH = 5;
    final String label, id;
    final int rgb, minX, maxX, minZ, maxZ;
    final Vec3 spawn, statue;
    final Box box;

    DragonKind(String label, int rgb, int minX, int maxX, int minZ, int maxZ, Vec3 spawn, Vec3 statue, Box box) {
        this.label = label;
        id = label.toLowerCase(Locale.ROOT);
        this.rgb = rgb;
        this.minX = minX;
        this.maxX = maxX;
        this.minZ = minZ;
        this.maxZ = maxZ;
        this.spawn = spawn;
        this.statue = statue;
        this.box = box;
    }

    static List<DragonKind> order(String input, String fallback) {
        var result = new LinkedHashSet<DragonKind>();
        var words = new StringTokenizer((input + " " + fallback).toLowerCase(Locale.ROOT), " ,\t\n");
        while (words.hasMoreTokens()) {
            String word = words.nextToken();
            for (var k : ALL) if (k.id.equals(word)) result.add(k);
        }
        return List.copyOf(result);
    }

    static DragonKind atParticle(double x, double z) {
        for (var k : ALL) {
            if (x >= k.minX && x <= k.maxX && z >= k.minZ && z <= k.maxZ) return k;
        }
        return null;
    }

    static DragonKind atStatue(Vec3 corner) {
        for (var k : ALL) {
            if (k.statue.x() == corner.x() && k.statue.z() == corner.z()
                    && Math.abs(k.statue.y() - corner.y()) <= STATUE_REACH) return k;
        }
        return null;
    }

    /** The place above or below the box counts too: Blue spawns two blocks under its own. */
    static DragonKind inBox(Vec3 p) {
        for (var k : ALL) {
            var a = k.box.min();
            var b = k.box.max();
            if (p.x() >= a.x() && p.x() <= b.x() && p.y() >= 8 && p.y() <= 30
                    && p.z() >= a.z() && p.z() <= b.z()) return k;
        }
        return null;
    }
}
