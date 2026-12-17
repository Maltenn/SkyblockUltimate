package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class WeirdoPlaces {
    private WeirdoPlaces() {}

    record Body(String name, Vec3 feet, Box box) {}

    /** Mobs arrive nearest first. Before tab, require a distinct, clean row including the speaker. */
    static List<Body> nearby(List<Mob> mobs, Set<String> names) {
        List<Body> bodies = new ArrayList<>();
        for (Mob mob : mobs) {
            if (mob.box().isEmpty() || !(names.isEmpty() ? CluePatterns.NAME.compiled().matcher(mob.name()).matches()
                    : names.contains(mob.name()))) {
                continue;
            }
            if (bodies.stream().noneMatch(b -> b.name().equals(mob.name())
                    || b.feet().distanceTo(mob.position()) > 24)) {
                bodies.add(new Body(mob.name(), mob.position(), mob.box().get()));
                if (bodies.size() == 3) {
                    break;
                }
            }
        }
        return bodies;
    }

    static Map<String, Box> chests(List<Body> bodies) {
        if (bodies.size() != 3) {
            return Map.of();
        }
        int middle = 0;
        double span = 0;
        for (int i = 0; i < 3; i++) {
            double d = bodies.get((i + 1) % 3).feet().distanceTo(bodies.get((i + 2) % 3).feet());
            if (d > span) {
                middle = i;
                span = d;
            }
        }
        Vec3 a = bodies.get((middle + 1) % 3).feet();
        Vec3 b = bodies.get((middle + 2) % 3).feet();
        Vec3 m = bodies.get(middle).feet();
        boolean alongX = Math.abs(a.x() - b.x()) > Math.abs(a.z() - b.z());
        double dx = m.x() - (a.x() + b.x()) / 2;
        double dz = m.z() - (a.z() + b.z()) / 2;
        double offset = alongX ? dz : dx;
        if (span < 3 || span > 24 || Math.abs(a.y() - b.y()) > 0.3 || Math.abs(m.y() - a.y()) > 0.3
                || Math.abs(alongX ? a.z() - b.z() : a.x() - b.x()) > 0.35
                || Math.abs(alongX ? dx : dz) > 0.5 || Math.abs(Math.abs(offset) - 1) > 0.35) {
            return Map.of();
        }
        // Orient the outer axis u=(vz,-vx) from the middle offset v, independent of mob order.
        int sign = offset > 0 ? 1 : -1;
        int ux = alongX ? sign : 0;
        int uz = alongX ? 0 : -sign;
        Map<String, Box> result = new HashMap<>();
        for (Body body : bodies) {
            Vec3 p = body.feet();
            result.put(body.name(), Box.block((int) Math.floor(p.x()) + ux, (int) Math.floor(p.y()),
                    (int) Math.floor(p.z()) + uz));
        }
        return result;
    }
}
