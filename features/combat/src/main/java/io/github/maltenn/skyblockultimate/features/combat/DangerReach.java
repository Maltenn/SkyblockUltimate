package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;

final class DangerReach {
    private DangerReach() {}

    record Overhead(String name, double distance, Optional<Box> box) {}

    static double gap(Box body, Vec3 feet) {
        double x = Math.clamp(feet.x(), body.min().x(), body.max().x());
        double z = Math.clamp(feet.z(), body.min().z(), body.max().z());
        return Math.hypot(x - feet.x(), z - feet.z());
    }

    static Optional<Overhead> dropship(List<Mob> mobs, Vec3 feet, double range) {
        Overhead best = null;
        for (Mob mob : mobs) {
            Vec3 p = mob.position();
            if (p.y() <= feet.y() + 2) continue;
            double distance = Math.hypot(p.x() - feet.x(), p.z() - feet.z());
            if (distance > range || best != null && distance >= best.distance()) continue;
            if (KuudraDangerPatterns.DROPSHIP.compiled().matcher(mob.name()).matches()) {
                best = new Overhead(mob.name(), distance, mob.box());
            }
        }
        return Optional.ofNullable(best);
    }
}
