package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;
import java.util.HashMap;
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
    private final IdSet ids = new IdSet();
    private boolean[] hides = new boolean[0];
    private long reads;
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
        for (int i = 0; i < mobs.size(); i++) if (confirmed(mobs.get(i))) count++;
        gate(count, rules, now);
        if (!active) return new Result(Set.of(), count, 0, false);

        reads++;
        int seen = 0;
        int hidden = 0;
        if (hides.length < mobs.size()) hides = new boolean[mobs.size()];
        else Arrays.fill(hides, false);
        Vec3 eye = feet.add(0, 1.62, 0);
        Vec3 direction = look.map(SludgePlan::direction).orElse(null);
        for (int i = 0; i < mobs.size(); i++) {
            Mob mob = mobs.get(i);
            if (!confirmed(mob)) continue;
            Track track = tracks.computeIfAbsent(mob.id(), ignored -> new Track());
            if (track.read != reads) seen++;
            track.read = reads;
            if (track.keep(feet.distanceTo(mob.position()), now, rules.radius)
                    || seen <= rules.nearest || Exceptions.keep(mob, NO_NAMES, true)
                    || mob.health().isEmpty() || mob.maxHealth().isEmpty()
                    || mob.health().getAsLong() < mob.maxHealth().getAsLong()
                    || aimed(eye, direction, mob.box().orElseThrow().center())) continue;
            hides[i] = true;
            hidden++;
            ids.add(mob.id());
        }
        if (tracks.size() > seen) tracks.values().removeIf(track -> track.read != reads);
        if (hidden > 0) addTags(mobs, tags);
        return new Result(ids.take(), count, hidden, true);
    }

    private static final class Track {
        // The last second, oldest first. Five reads a second fit without growing.
        private long[] times = new long[8];
        private double[] distances = new double[8];
        private int first;
        private int end;
        private long read;
        private long keepUntil = Long.MIN_VALUE;
        private boolean close;

        boolean keep(double distance, long now, long radius) {
            close = distance <= radius || (close && distance < radius + 2);
            while (first < end && now - times[first] > 1000) first++;
            // Decreasing distances: the front is the farthest reading in the last second.
            while (first < end && distances[end - 1] <= distance) end--;
            if (first < end && distances[first] - distance > 1) keepUntil = now + 3000;
            add(now, distance);
            return close || now < keepUntil;
        }

        private void add(long now, double distance) {
            if (end == times.length) {
                int size = end - first;
                boolean grow = size * 2 > times.length;
                long[] newTimes = grow ? new long[times.length * 2] : times;
                double[] newDistances = grow ? new double[times.length * 2] : distances;
                System.arraycopy(times, first, newTimes, 0, size);
                System.arraycopy(distances, first, newDistances, 0, size);
                times = newTimes;
                distances = newDistances;
                first = 0;
                end = size;
            }
            times[end] = now;
            distances[end++] = distance;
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

    /** Adds the labels that only hidden bodies claim. */
    private void addTags(List<Mob> mobs, List<NameTag> tags) {
        for (int t = 0; t < tags.size(); t++) {
            NameTag tag = tags.get(t);
            boolean claimed = false;
            boolean kept = false;
            for (int i = 0; i < mobs.size() && !kept; i++) {
                Mob mob = mobs.get(i);
                if (hides[i]) claimed = claimed || claims(mob, tag);
                else kept = mob.id() == tag.id() || claims(mob, tag); // A tag-only mob's id is the stand itself.
            }
            if (claimed && !kept) ids.add(tag.id());
        }
    }

    private static boolean claims(Mob mob, NameTag tag) {
        Vec3 p = mob.position();
        Vec3 t = tag.position();
        double dx = t.x() - p.x(), dz = t.z() - p.z();
        return t.y() >= p.y() && t.y() <= p.y() + 4 && dx * dx + dz * dz <= 2.25 && mob.lines().contains(tag.text());
    }
}
