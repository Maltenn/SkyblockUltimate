package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Connected components of placed door material in one scan. */
final class DoorScan {
    static final String COAL = "minecraft:coal_block";
    static final String RED = "minecraft:red_terracotta";
    static final int MAX_THICK = 3; // Skyblocker and Odin both draw a door three blocks deep
    static final int MIN_WIDE = 3; // tune from a recording
    static final int MAX_WIDE = 5; // tune from a recording
    static final int MIN_TALL = 3; // tune from a recording
    static final int MAX_TALL = 5; // tune from a recording
    static final double MIN_FILL = 0.6; // tune from a recording

    enum Kind { WITHER, BLOOD }

    record Door(Kind kind, Box box) {
        boolean overlaps(Door other) {
            Vec3 a = box.min(), b = box.max(), c = other.box.min(), d = other.box.max();
            return kind == other.kind && a.x() < d.x() && b.x() > c.x()
                    && a.y() < d.y() && b.y() > c.y() && a.z() < d.z() && b.z() > c.z();
        }

        double volume() {
            Vec3 a = box.min(), b = box.max();
            return (b.x() - a.x()) * (b.y() - a.y()) * (b.z() - a.z());
        }
    }

    private DoorScan() {}

    static List<Door> find(List<BlockSeen> blocks) {
        var coal = new HashSet<Long>();
        var red = new HashSet<Long>();
        for (var block : blocks) {
            if (block.holder() != BlockSeen.Holder.PLACED) continue;
            Vec3 p = block.position();
            switch (block.block()) {
                case COAL -> coal.add(pack((int) p.x(), (int) p.y(), (int) p.z()));
                case RED -> red.add(pack((int) p.x(), (int) p.y(), (int) p.z()));
                default -> { }
            }
        }
        var doors = new ArrayList<Door>();
        collect(coal, Kind.WITHER, doors);
        collect(red, Kind.BLOOD, doors);
        return doors;
    }

    // Signed 26-bit x and z, 12-bit y. Repack neighbours so crossing zero never carries.
    private static long pack(int x, int y, int z) {
        return ((long) x << 38) | ((z & 0x3ffffffL) << 12) | (y & 0xfff);
    }

    private static void collect(Set<Long> blocks, Kind kind, List<Door> doors) {
        if (blocks.isEmpty()) return;
        var pending = new ArrayDeque<Long>();
        // Snapshot the seeds once so many isolated blocks still cost linear time.
        for (long seed : List.copyOf(blocks)) {
            if (!blocks.remove(seed)) continue;
            pending.add(seed);
            int minX = Integer.MAX_VALUE, minY = minX, minZ = minX;
            int maxX = Integer.MIN_VALUE, maxY = maxX, maxZ = maxX;
            int count = 0;
            while (!pending.isEmpty()) {
                long pos = pending.remove();
                int x = (int) (pos >> 38), z = (int) (pos << 26 >> 38), y = (int) (pos << 52 >> 52);
                count++;
                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                minZ = Math.min(minZ, z);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
                maxZ = Math.max(maxZ, z);
                for (int delta = -1; delta <= 1; delta += 2) {
                    visit(blocks, pending, pack(x + delta, y, z));
                    visit(blocks, pending, pack(x, y + delta, z));
                    visit(blocks, pending, pack(x, y, z + delta));
                }
            }
            int dx = maxX - minX + 1, dz = maxZ - minZ + 1, height = maxY - minY + 1;
            int width = Math.max(dx, dz);
            if (Math.min(dx, dz) <= MAX_THICK && width >= MIN_WIDE && width <= MAX_WIDE
                    && height >= MIN_TALL && height <= MAX_TALL && count >= MIN_FILL * dx * dz * height) {
                doors.add(new Door(kind, new Box(new Vec3(minX, minY, minZ),
                        new Vec3(maxX + 1, maxY + 1, maxZ + 1))));
            }
        }
    }

    private static void visit(Set<Long> blocks, ArrayDeque<Long> pending, long pos) {
        if (blocks.remove(pos)) pending.add(pos);
    }
}
