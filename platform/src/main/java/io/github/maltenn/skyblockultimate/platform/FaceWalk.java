package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.function.Predicate;

/** Flood fill bounded by visible faces. A blocked ray spends the same budget whatever is behind it. */
final class FaceWalk {
    private static final int RAYS = 600;

    enum Cell { SAME, AIR, OTHER, UNLOADED }

    interface Lookup {
        Cell at(Vec3 corner);
    }

    private FaceWalk() {}

    static Optional<FacePlane> read(Vec3 eyes, String block, Vec3 target, String side, int max,
                                    Lookup lookup, Predicate<Vec3> clear) {
        Vec3 normal = switch (side) {
            case "west" -> new Vec3(-1, 0, 0);
            case "east" -> new Vec3(1, 0, 0);
            case "down" -> new Vec3(0, -1, 0);
            case "up" -> new Vec3(0, 1, 0);
            case "north" -> new Vec3(0, 0, -1);
            case "south" -> new Vec3(0, 0, 1);
            default -> throw new IllegalArgumentException(side);
        };
        int limit = Math.clamp(max, 1, 256);
        var cells = new ArrayList<Vec3>();
        var queue = new ArrayDeque<Vec3>();
        var seen = new HashSet<Vec3>();
        queue.add(target);
        int rays = 0;
        while (!queue.isEmpty() && cells.size() < limit && rays < RAYS) {
            Vec3 p = queue.remove();
            if (!seen.add(p)) continue;
            rays++;
            if (!clear.test(p.add(.5 + .55 * normal.x(), .5 + .55 * normal.y(), .5 + .55 * normal.z()))) continue;
            Cell state = lookup.at(p);
            if (state == Cell.UNLOADED) return Optional.empty();
            if (state != Cell.SAME) continue;
            Vec3 front = p.add(normal.x(), normal.y(), normal.z());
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
        return Optional.of(new FacePlane(block, target, side, cells, cells.size() == limit || rays == RAYS));
    }
}
