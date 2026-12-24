package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The green sparks one Egglocator use sends towards the egg. They fly the same kind of curve as the Diana spade's
 * trail, so the start of the curve tells where it ends.
 */
final class EggTrail {
    static final String SPARK = "minecraft:happy_villager";
    static final long WATCH = 5000;
    /** The first spark starts at the player. */
    private static final double NEAR = 6;
    private static final double STEP = 3;
    private static final double REACH = 600;
    private static final double LIFT = 3;

    private final ItemUsed use;
    private final List<Vec3> points = new ArrayList<>();
    private long last;

    EggTrail(ItemUsed use) { this.use = use; }

    boolean finished(long now) { return now - use.atMillis() >= WATCH; }
    int size() { return points.size(); }

    boolean accept(ParticleSent spark) {
        long age = spark.atMillis() - use.atMillis();
        if (!SPARK.equals(spark.type()) || spark.count() != 1 || spark.speed() != 0 || age < 0 || age >= WATCH) return false;
        Vec3 at = spark.position();
        // A lone spark of something else, such as a crop, never holds the start.
        if (points.size() == 1 && spark.atMillis() - last > 500) points.clear();
        if (points.isEmpty()) {
            if (at.distanceTo(use.eye()) > NEAR) return false;
        } else {
            if (at.distanceTo(points.getLast()) > STEP) return false;
            for (Vec3 seen : points) if (at.distanceTo(seen) < .01) return false;
        }
        points.add(at);
        last = spark.atMillis();
        return true;
    }

    /** Where the curve ends, once four sparks fix it. */
    Optional<Vec3> end() {
        return TrailFit.cubic(points).map(EggTrail::end).filter(end -> {
            double far = end.distanceTo(use.eye());
            return Double.isFinite(far) && far <= REACH;
        });
    }

    private static Vec3 end(TrailFit fit) {
        Vec3 start = fit.tangent(0);
        double pitch = Math.toRadians(TrailFit.pitchFromTangent(start, LIFT));
        double control = Math.sqrt(16 + LIFT * LIFT - 8 * LIFT * Math.sin(pitch));
        return fit.at(3 * control / start.distanceTo(new Vec3(0, 0, 0)));
    }
}
