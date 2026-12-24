package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Avoided;
import java.util.List;

/**
 * The places one trail keeps out of. A straight step may lead out of a place that it begins in, but never into or
 * through one, so a way that has left a place cannot come back.
 */
final class WalkAvoid {
    /** How much nearer to the middle than the player already is a way out may pass. */
    private static final double SLACK = 1;

    final List<Avoided> places;
    /** Around each middle, what stays closed to a player inside: it shrinks to just short of where they stand. */
    private final double[] core;

    WalkAvoid(List<Avoided> places) {
        this.places = List.copyOf(places);
        core = new double[this.places.size()];
    }

    /** The player is here now. Call it before {@link #open}. */
    void stand(Vec3 feet) {
        for (int i = 0; i < core.length; i++) {
            var place = places.get(i);
            core[i] = Math.min(place.radius(), Math.max(0, place.middle().distanceTo(feet) - SLACK));
        }
    }

    boolean open(Vec3 from, Vec3 to) {
        return open(from.x(), from.y(), from.z(), to.x(), to.y(), to.z());
    }

    /** Whether the straight line from one point to the other keeps out. */
    boolean open(double x, double y, double z, double toX, double toY, double toZ) {
        for (int i = 0; i < core.length; i++) {
            var middle = places.get(i).middle();
            double radius = places.get(i).radius();
            double dx = toX - x, dy = toY - y, dz = toZ - z;
            double mx = middle.x() - x, my = middle.y() - y, mz = middle.z() - z;
            double length = dx * dx + dy * dy + dz * dz;
            double t = length == 0 ? 0 : Math.clamp((mx * dx + my * dy + mz * dz) / length, 0, 1);
            double ox = mx - t * dx, oy = my - t * dy, oz = mz - t * dz;
            double closed = mx * mx + my * my + mz * mz < radius * radius ? core[i] : radius;
            if (ox * ox + oy * oy + oz * oz < closed * closed) return false;
        }
        return true;
    }
}
