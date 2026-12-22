package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.BlockLine;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.platform.FaceWalk.Cell;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** A straight walk that asks what a cell holds only after a clear line to it. */
final class LineWalk {
    private static final int LONGEST = 96;
    private static final List<String> SIDES = List.of("west", "east", "down", "up", "north", "south");

    private LineWalk() {}

    /** @param facing the level direction the player looks in */
    static Optional<BlockLine> read(Vec3 eyes, String block, Vec3 target, String side, String facing, boolean sneaking,
                                    int max, FaceWalk.Lookup lookup, FaceWalk.Sight sight, List<Box> shape) {
        Vec3 face = FaceWalk.normal(side);
        boolean level = face.y() == 0;
        Vec3 way = FaceWalk.normal(facing);
        if (sneaking && level) way = new Vec3(-face.x(), 0, -face.z());
        Vec3 cell = sneaking ? target : target.add(face.x(), face.y(), face.z());
        var cells = new ArrayList<Vec3>();
        int limit = Math.clamp(max, 1, LONGEST);
        boolean covered = false;
        while (cells.size() < limit) {
            Seen seen = sneaking ? faces(eyes, cell, sight) : middle(cell, sight);
            if (seen == Seen.HIDDEN) covered = true;
            if (seen != Seen.CLEAR) break;
            Cell holds = lookup.at(cell);
            if (holds == Cell.UNLOADED) covered = true;
            if (holds != (sneaking ? Cell.SAME : Cell.AIR)) break;
            cells.add(cell);
            cell = cell.add(way.x(), 0, way.z());
        }
        return cells.isEmpty() ? Optional.empty()
                : Optional.of(new BlockLine(block, target, side, sneaking, cells, covered, shape));
    }

    private enum Seen { CLEAR, FILLED, HIDDEN }

    private static Seen middle(Vec3 cell, FaceWalk.Sight sight) {
        Vec3 blocker = sight.blocker(cell.add(.5, .5, .5));
        return blocker == null ? Seen.CLEAR : blocker.equals(cell) ? Seen.FILLED : Seen.HIDDEN;
    }

    private static Seen faces(Vec3 eyes, Vec3 cell, FaceWalk.Sight sight) {
        for (String side : SIDES) {
            Vec3 n = FaceWalk.normal(side);
            double toward = (eyes.x() - cell.x() - .5) * n.x() + (eyes.y() - cell.y() - .5) * n.y()
                    + (eyes.z() - cell.z() - .5) * n.z();
            if (toward <= .5) continue;
            Vec3 blocker = sight.blocker(cell.add(.5 + .51 * n.x(), .5 + .51 * n.y(), .5 + .51 * n.z()));
            if (blocker == null || blocker.equals(cell)) return Seen.CLEAR;
        }
        return Seen.HIDDEN;
    }
}
