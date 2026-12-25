package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** Relative (0,0,0) translated by lever height. Facing +Z, assume +X is left. */
record WaterFrame(Vec3 origin, int dx, int dz) {
    static final String LEVER = "minecraft:lever";
    static final int SOURCE = 6;
    private static final WaterFrame LEVERS = new WaterFrame(new Vec3(0, 0, 0), 0, 1);
    static final List<String> NAMES = List.of("Coal", "Gold", "Quartz", "Diamond", "Emerald", "Terracotta", "Water");
    static final List<String> IDS = List.of("minecraft:coal_block", "minecraft:gold_block", "minecraft:quartz_block",
            "minecraft:diamond_block", "minecraft:emerald_block", "minecraft:terracotta", "minecraft:water");

    static WaterFrame of(RoomFrame room) {
        var origin = PuzzleRoom.world(room, 0, 0, 0);
        var forward = PuzzleRoom.world(room, 0, 0, 1);
        return new WaterFrame(origin, (int) (forward.x() - origin.x()), (int) (forward.z() - origin.z()));
    }

    /** Ticks from one lever to the next: both in reach, or a run at the normal speed. */
    static int walk(double distance) {
        return 4 + (int) (Math.max(0, distance - 8) * 20 / 5.6);
    }

    static int walk(int from, int to) {
        return walk(LEVERS.lever(from).distanceTo(LEVERS.lever(to)));
    }

    Vec3 at(int x, int y, int z) {
        return origin.add(x * dz + z * dx, y, z * dz - x * dx);
    }

    int height() { return (int) origin.y() + 61; }

    Vec3 lever(int type) {
        if (type == SOURCE) return at(15, 60, 5);
        return at(type < 3 ? 20 : 10, 61, 10 + 5 * Math.min(type, 5 - type));
    }

    int lever(Vec3 p) {
        for (int i = 0; i <= SOURCE; i++) if (lever(i).equals(p)) return i;
        return -1;
    }

    Vec3 cell(int index, int plane) {
        return at(6 + index % 19, 58 + index / 19, 26 + plane);
    }

    int index(Vec3 p) {
        double x = p.x() - origin.x(), z = p.z() - origin.z();
        int col = (int) (x * dz - z * dx) - 6;
        int row = (int) (p.y() - origin.y()) - 58;
        int plane = (int) (x * dx + z * dz) - 26;
        return col < 0 || col >= 19 || row < 0 || row >= 24 || plane < 0 || plane > 1
                ? -1 : plane * WaterBoard.SIZE + row * 19 + col;
    }

    boolean near(Vec3 player) {
        Vec3 start = at(15, 60, 5).add(.5, .5, .5);
        double x = player.x() - start.x(), z = player.z() - start.z();
        double side = Math.abs(x * dz - z * dx), forward = x * dx + z * dz;
        if (side <= 5.5 && forward >= -.5 && forward <= 15.5 && Math.abs(player.y() - height()) <= 4) return true;
        return Math.hypot(Math.max(0, side - 9.5), Math.hypot(forward - 21,
                Math.max(0, Math.abs(player.y() - origin.y() - 70) - 12))) <= 12;
    }

    static Optional<WaterFrame> find(List<BlockSeen> blocks) {
        Set<Vec3> levers = new HashSet<>();
        for (var b : blocks) {
            if (LEVER.equals(b.block()) && b.holder() == BlockSeen.Holder.PLACED) levers.add(b.position());
        }
        if (levers.size() < 7) return Optional.empty();
        for (var source : levers) {
            int x = 0, z = 1;
            for (int i = 0; i < 4; i++) {
                var f = new WaterFrame(source.add(-15 * z - 5 * x, -60, 15 * x - 5 * z), x, z);
                if (f.matches(levers, source)) return Optional.of(f);
                int old = x;
                x = z;
                z = -old;
            }
        }
        return Optional.empty();
    }

    private boolean matches(Set<Vec3> levers, Vec3 source) {
        for (int i = 0; i < SOURCE; i++) if (!levers.contains(lever(i))) return false;
        for (var p : levers) {
            double x = p.x() - source.x(), z = p.z() - source.z();
            double forward = x * dx + z * dz;
            if (Math.abs(x * dz - z * dx) <= 5 && forward >= 0 && forward <= 15
                    && p.y() >= source.y() && p.y() <= height() && lever(p) < 0) return false;
        }
        return true;
    }
}
