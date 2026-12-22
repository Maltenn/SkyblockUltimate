package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** One Hollows visit. Times are milliseconds and mobs arrive nearest first. */
final class SludgePlan {
    record Rules(long crowd, long radius, long nearest, long linger) {}
    record Result(Set<Integer> ids, int near, int hidden, boolean active) {}
    private static final Exceptions.Rules NO_NAMES = new Exceptions.Rules(Set.of());
    private static final double AIM = Math.cos(Math.toRadians(10));
    private final Map<Integer, Track> tracks = new HashMap<>();
    private boolean active;
    private long since = Long.MIN_VALUE;

    private static boolean confirmed(Mob mob) {
        return mob.box().isPresent() && "Sludge".equalsIgnoreCase(mob.name());
    }

    private void gate(int count, Rules rules, long now) {
        boolean changing = active ? count * 10L < rules.crowd * 7 : count >= rules.crowd;
        if (!changing) {
            since = Long.MIN_VALUE;
            return;
        }
        if (since == Long.MIN_VALUE) since = now;
        if (now - since >= (active ? rules.linger * 1000 : 1000)) {
            active = !active;
            since = Long.MIN_VALUE;
            if (!active) tracks.clear();
        }
    }

    Result read(List<Mob> mobs, List<NameTag> tags, Vec3 feet, Optional<Look> look, long now, Rules rules) {
        int count = 0;
        for (Mob mob : mobs) if (confirmed(mob)) count++;
        gate(count, rules, now);
        if (!active) return new Result(Set.of(), count, 0, false);

        Set<Integer> spared = Exceptions.keepIds(mobs, NO_NAMES);
        Set<Integer> seen = new HashSet<>();
        Set<Integer> bodies = new HashSet<>();
        Vec3 eye = feet.add(0, 1.62, 0);
        Vec3 direction = look.map(SludgePlan::direction).orElse(null);
        for (Mob mob : mobs) {
            if (!confirmed(mob)) continue;
            seen.add(mob.id());
            Track track = tracks.computeIfAbsent(mob.id(), ignored -> new Track());
            if (track.keep(feet.distanceTo(mob.position()), now, rules.radius)
                    || seen.size() <= rules.nearest || spared.contains(mob.id())
                    || mob.health().isEmpty() || mob.maxHealth().isEmpty()
                    || mob.health().getAsLong() < mob.maxHealth().getAsLong()
                    || aimed(eye, direction, mob.box().orElseThrow().center())) continue;
            bodies.add(mob.id());
        }
        tracks.keySet().retainAll(seen);
        int hidden = bodies.size();
        if (hidden > 0) addTags(bodies, mobs, tags);
        return new Result(Set.copyOf(bodies), count, hidden, true);
    }

    private record Sample(long time, double distance) {}

    private static final class Track {
        private final ArrayDeque<Sample> recent = new ArrayDeque<>();
        private long keepUntil = Long.MIN_VALUE;
        private boolean close;

        boolean keep(double distance, long now, long radius) {
            close = distance <= radius || (close && distance < radius + 2);
            while (!recent.isEmpty() && now - recent.getFirst().time > 1000) recent.removeFirst();
            // Decreasing distances: the front is the farthest reading in the last second.
            while (!recent.isEmpty() && recent.getLast().distance <= distance) recent.removeLast();
            if (!recent.isEmpty() && recent.getFirst().distance - distance > 1) keepUntil = now + 3000;
            recent.addLast(new Sample(now, distance));
            return close || now < keepUntil;
        }
    }

    private static Vec3 direction(Look look) {
        double yaw = Math.toRadians(look.yaw());
        double pitch = Math.toRadians(look.pitch());
        return new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
    }

    private static boolean aimed(Vec3 eye, Vec3 direction, Vec3 center) {
        if (direction == null) return false;
        double dot = (center.x() - eye.x()) * direction.x() + (center.y() - eye.y()) * direction.y()
                + (center.z() - eye.z()) * direction.z();
        return dot >= AIM * eye.distanceTo(center);
    }

    private static void addTags(Set<Integer> bodies, List<Mob> mobs, List<NameTag> tags) {
        Set<Integer> candidates = new HashSet<>();
        Set<Integer> keep = new HashSet<>();
        for (Mob mob : mobs) {
            boolean hidden = bodies.contains(mob.id());
            if (!hidden) keep.add(mob.id()); // A tag-only mob's id is the stand itself.
            Vec3 p = mob.position();
            for (NameTag tag : tags) {
                Vec3 t = tag.position();
                double dx = t.x() - p.x(), dz = t.z() - p.z();
                if (t.y() >= p.y() && t.y() <= p.y() + 4 && dx * dx + dz * dz <= 2.25
                        && mob.lines().contains(tag.text())) {
                    (hidden ? candidates : keep).add(tag.id());
                }
            }
        }
        candidates.removeAll(keep);
        bodies.addAll(candidates);
    }
}
