package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Stretch;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Cells of the Tunnels map that a way of the mod passes, and between which heights. Not walked by the player. */
final class TunnelsGround {
    record Cell(int x, int z, int low, int high) {
        private Cell and(Cell other) {
            return new Cell(x, z, Math.min(low, other.low), Math.max(high, other.high));
        }
    }

    private TunnelsGround() {}

    /** The Dwarven Mines are the same island: their ways lie above, below and beside the Tunnels and Base Camp. */
    private static boolean tunnels(Vec3 p) {
        return Math.abs(p.x()) < 125 && p.y() >= 110 && p.y() < 170 && p.z() >= 190;
    }

    static List<Cell> cells(List<Stretch> ground) {
        Map<Long, Cell> cells = new HashMap<>();
        for (var stretch : ground) {
            Vec3 a = stretch.from(), b = stretch.to();
            if (!tunnels(a) || !tunnels(b)) continue;
            int steps = Math.max(1, (int) Math.ceil(a.distanceTo(b) / 2));
            for (int i = 0; i <= steps; i++) {
                double t = i / (double) steps;
                int x = TunnelsFootprint.cell(a.x() + (b.x() - a.x()) * t), z = TunnelsFootprint.cell(a.z() + (b.z() - a.z()) * t);
                int y = (int) Math.floor(a.y() + (b.y() - a.y()) * t);
                cells.merge((long) x << 32 | z & 0xffffffffL, new Cell(x, z, y, y), Cell::and);
            }
        }
        return List.copyOf(cells.values());
    }
}
