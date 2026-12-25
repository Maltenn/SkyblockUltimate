package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/**
 * Connected blocks of one kind, from one the player aims at to the next through its six sides. Only a block with a clear
 * line from the eyes to the middle of one of its sides counts and leads on, so nothing hidden is told, not even that it is there.
 */
final class ClusterWalk {
    private static final int RAYS = 900;
    private static final String[] SIDES = {"west", "east", "down", "up", "north", "south"};

    private ClusterWalk() {}

    static Optional<FacePlane> read(Vec3 eyes, String block, Vec3 target, String side, int max,
                                    FaceWalk.Lookup lookup, FaceWalk.Sight sight, List<Box> shape) {
        int limit = Math.clamp(max, 1, 256);
        var cells = new ArrayList<Vec3>(List.of(target));
        var seen = new HashSet<Vec3>(List.of(target));
        int rays = 0;
        for (int i = 0; i < cells.size() && cells.size() < limit; i++) {
            for (String to : SIDES) {
                Vec3 step = FaceWalk.normal(to), next = cells.get(i).add(step.x(), step.y(), step.z());
                if (cells.size() == limit || !seen.add(next) || lookup.at(next) != FaceWalk.Cell.SAME) continue;
                boolean clear = false;
                for (String face : SIDES) {
                    Vec3 normal = FaceWalk.normal(face), middle = next.add(.5 + .5 * normal.x(), .5 + .5 * normal.y(), .5 + .5 * normal.z());
                    if (clear || (eyes.x() - middle.x()) * normal.x() + (eyes.y() - middle.y()) * normal.y()
                            + (eyes.z() - middle.z()) * normal.z() <= 0) continue;
                    if (++rays > RAYS) return result(eyes, block, target, side, cells, false, true, shape);
                    Vec3 blocker = sight.blocker(middle.add(.02 * normal.x(), .02 * normal.y(), .02 * normal.z()));
                    clear = blocker == null || blocker.equals(next);
                }
                if (clear) cells.add(next);
            }
        }
        return result(eyes, block, target, side, cells, cells.size() == limit, false, shape);
    }

    private static Optional<FacePlane> result(Vec3 eyes, String block, Vec3 target, String side, List<Vec3> cells,
                                              boolean partial, boolean covered, List<Box> shape) {
        Vec3 from = eyes.add(-.5, -.5, -.5);
        cells.subList(1, cells.size()).sort(Comparator.comparingDouble(from::distanceTo));
        return Optional.of(new FacePlane(block, target, side, cells, partial, covered, shape));
    }
}
