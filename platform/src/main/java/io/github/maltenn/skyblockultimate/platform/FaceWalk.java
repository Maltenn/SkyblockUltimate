package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** Flood fill bounded by visible faces. A blocked ray spends the same budget whatever is behind it. */
final class FaceWalk {
    private static final int RAYS = 600;

    enum Cell { SAME, AIR, OTHER, UNLOADED }

    interface Lookup {
        Cell at(Vec3 corner);
    }

    interface Sight {
        /** Corner of the first block on the way from the eyes to that point, or null when it is clear. */
        Vec3 blocker(Vec3 end);
    }

    private FaceWalk() {}

    static Optional<FacePlane> read(Vec3 eyes, String block, Vec3 target, String side, int max,
                                    Lookup lookup, Sight sight, List<Box> shape) {
        Vec3 normal = normal(side);
        int limit = Math.clamp(max, 1, 256);
        var cells = new ArrayList<Vec3>();
        var queue = new ArrayDeque<Vec3>();
        var seen = new HashSet<Vec3>();
        queue.add(target);
        int rays = 0;
        boolean covered = false;
        while (!queue.isEmpty() && cells.size() < limit && rays < RAYS) {
            Vec3 p = queue.remove();
            if (!seen.add(p)) continue;
            rays++;
            Vec3 front = p.add(normal.x(), normal.y(), normal.z());
            Vec3 blocker = sight.blocker(p.add(.5 + .55 * normal.x(), .5 + .55 * normal.y(), .5 + .55 * normal.z()));
            if (blocker != null) {
                // A block standing right on the plane is in plain sight and ends it. Anything else hides it.
                covered |= !blocker.equals(front) && !blocker.equals(p);
                continue;
            }
            Cell state = lookup.at(p);
            if (state == Cell.UNLOADED) return Optional.empty();
            if (state != Cell.SAME) continue;
            Cell space = lookup.at(front);
            if (space == Cell.UNLOADED) return Optional.empty();
            if (space != Cell.AIR) continue;
            cells.add(front);
            for (int step = -1; step <= 1; step += 2) {
                if (normal.x() == 0) queue.add(p.add(step, 0, 0));
                if (normal.y() == 0) queue.add(p.add(0, step, 0));
                if (normal.z() == 0) queue.add(p.add(0, 0, step));
            }
        }
        if (cells.isEmpty()) return Optional.empty();
        Vec3 relativeEyes = eyes.add(-.5, -.5, -.5);
        cells.subList(1, cells.size()).sort(Comparator.comparingDouble(relativeEyes::distanceTo));
        return Optional.of(new FacePlane(block, target, side, cells, cells.size() == limit || rays == RAYS,
                covered, shape));
    }

    static Vec3 normal(String side) {
        return switch (side) {
            case "west" -> new Vec3(-1, 0, 0);
            case "east" -> new Vec3(1, 0, 0);
            case "down" -> new Vec3(0, -1, 0);
            case "up" -> new Vec3(0, 1, 0);
            case "north" -> new Vec3(0, 0, -1);
            case "south" -> new Vec3(0, 0, 1);
            default -> throw new IllegalArgumentException(side);
        };
    }
}
