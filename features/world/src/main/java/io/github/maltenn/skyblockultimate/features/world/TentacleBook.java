package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class TentacleBook {
    static final class Arm {
        BodySeen body;
        double distance;
        long seen, lastHit = -500;
        /** Own clicks, and flashes from anyone. */
        int own, seenHits;
        boolean damaged;

        /** Every hit makes it flash, a moment after the click. Without flashes the own clicks are all we know. */
        int hits() { return seenHits > 0 ? seenHits : own; }

        String label(int phase) {
            int hits = hits();
            if (damaged && body.health().isPresent() && body.maxHealth().orElse(0) > 0)
                return Math.round(body.health().getAsDouble()) + "/" + Math.round(body.maxHealth().getAsDouble());
            if (hits == 0) return "";
            if (phase == 5) return hits + (hits == 1 ? " hit" : " hits");
            return hits + (phase == 4 ? "/3 hits" : "/4 hits");
        }
    }

    private final Map<Integer, Arm> known = new HashMap<>();
    private final List<BodySeen> slimes = new ArrayList<>();
    final List<Arm> ground = new ArrayList<>();

    void clear() {
        known.clear();
        ground.clear();
    }

    boolean hit(int id, long now) {
        Arm arm = known.get(id);
        if (arm == null || now - arm.seen >= 1000) return false;
        if (now - arm.lastHit >= 500) {
            arm.own++;
            arm.lastHit = now;
        }
        return true;
    }

    boolean hurt(int id) {
        Arm arm = known.get(id);
        if (arm == null) return false;
        arm.seenHits++;
        return true;
    }

    void death(int id) {
        Arm arm = known.remove(id);
        if (arm != null) ground.remove(arm);
    }

    private static boolean aligned(Vec3 a, Vec3 b) {
        double x = a.x() - b.x(), z = a.z() - b.z();
        return x * x + z * z <= 1;
    }

    private static boolean tagged(BodySeen b, List<Mob> mobs, List<NameTag> tags) {
        for (var mob : mobs)
            if (mob.id() == b.id() || aligned(mob.position(), b.position())) return true;
        for (var tag : tags) {
            Vec3 p = tag.position();
            if (p.y() >= b.position().y() && p.y() <= b.box().max().y() + 2 && aligned(p, b.position()))
                return true;
        }
        return false;
    }

    boolean scan(List<BodySeen> bodies, List<Mob> mobs, List<NameTag> tags, BacteFight fight,
                 Vec3 feet, double floor, long now) {
        slimes.clear();
        ground.clear();
        for (int i = 0; i < bodies.size(); i++) {
            BodySeen b = bodies.get(i);
            if (fight.phase != 0 && feet != null && b.type().equals("minecraft:slime")
                    && b.id() != fight.id && !tagged(b, mobs, tags)) slimes.add(b);
        }
        if (fight.phase == 0) return false;
        boolean added = false;
        if (!known.isEmpty()) known.values().removeIf(a -> now - a.seen >= 1000);
        if (!slimes.isEmpty()) slimes.sort(Comparator.comparingDouble(b -> b.position().y()));
        outer: for (int i = 0; i < slimes.size(); i++) {
            var b = slimes.get(i);
            double width = b.box().max().x() - b.box().min().x();
            // Subtracting the box edges can round a two-block width down by a few ulps.
            if (width < 2 - 1e-7 || width > 4.3 + 1e-7 || Math.abs(b.position().y() - floor) > 3) continue;
            for (int j = 0; j < i; j++) if (aligned(slimes.get(j).position(), b.position())) continue outer;
            Arm arm = known.get(b.id());
            if (arm == null) {
                arm = new Arm();
                known.put(b.id(), arm);
                added = true;
            } else if (arm.body.health().orElse(0) > b.health().orElse(Double.MAX_VALUE)) arm.damaged = true;
            arm.body = b;
            arm.distance = feet.distanceTo(b.position());
            arm.seen = now;
            ground.add(arm);
        }
        if (!ground.isEmpty()) ground.sort(Comparator.comparingDouble(a -> a.distance));
        return added;
    }
}
