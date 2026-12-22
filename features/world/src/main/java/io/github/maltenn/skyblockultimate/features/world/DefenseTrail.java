package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * A defense block on its way: the enchanted hit sparks between a hurt Auto mob and the place its block
 * appears. Idea and names from SkyHanni LivingCaveDefenseBlocks.kt.
 */
final class DefenseTrail {
    static final String SPARK = "minecraft:enchanted_hit";
    static final Set<String> MOBS = Set.of("Autonull", "Autocap", "Autochest", "Autopants", "Autoboots");
    static final int SHOW_MILLIS = 300, KEEP_MILLIS = 2000, SLIDE_MILLIS = 120, LIMIT = 4;
    private static final double STEP = 1.5, SOURCE = 2.5, LANDING = 15;

    /** Corners of the block that moves, and the mob it left. */
    record Moving(int owner, Vec3 from, Vec3 to, long since, long last) {}

    private final List<Moving> trails = new ArrayList<>();

    /** Returns whether this spark moved or started a trail. */
    boolean spark(Vec3 at, long now, List<BodySeen> bodies, Function<Integer, Optional<String>> names) {
        expire(now);
        Vec3 corner = at.add(-.5, 0, -.5);
        int nearest = -1;
        double best = STEP;
        for (int i = 0; i < trails.size(); i++) {
            double d = trails.get(i).to.distanceTo(corner);
            if (d <= best) {
                best = d;
                nearest = i;
            }
        }
        if (nearest >= 0) {
            var old = trails.get(nearest);
            trails.set(nearest, best < .05 ? new Moving(old.owner, old.from, old.to, old.since, now)
                    : new Moving(old.owner, old.to, corner, now, now));
            return true;
        }
        int owner = source(at.add(0, -1.5, 0), bodies, names);
        if (owner < 0) return false;
        if (trails.size() == LIMIT) trails.removeFirst();
        trails.add(new Moving(owner, corner, corner, now, now));
        return true;
    }

    private static int source(Vec3 feet, List<BodySeen> bodies, Function<Integer, Optional<String>> names) {
        double best = SOURCE;
        int id = -1;
        for (var body : bodies) {
            double d = body.position().distanceTo(feet);
            if (d > best || !DefenseBlockWatch.hurt(body)) continue;
            if (!names.apply(body.id()).map(MOBS::contains).orElse(false)) continue;
            best = d;
            id = body.id();
        }
        return id;
    }

    /** The mob whose block just landed here, if its trail came near. The trail ends there. */
    Optional<Integer> landed(Vec3 corner, long now) {
        expire(now);
        Moving found = null;
        double best = LANDING;
        for (var trail : trails) {
            double d = trail.to.distanceTo(corner);
            if (d <= best) {
                best = d;
                found = trail;
            }
        }
        trails.remove(found);
        return Optional.ofNullable(found).map(Moving::owner);
    }

    private void expire(long now) { trails.removeIf(t -> now - t.last > KEEP_MILLIS); }

    void clear() { trails.clear(); }

    boolean empty() { return trails.isEmpty(); }

    /** Trails with a spark in the last moment. */
    List<Moving> shown(long now) {
        expire(now);
        return trails.stream().filter(t -> now - t.last <= SHOW_MILLIS).toList();
    }
}
