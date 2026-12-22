package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.OrbSignals.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Short-lived packet tracks. Only the caller can establish visibility. */
final class OrbWatch {
    private static final int LIMIT = 32, HISTORY = 128, MEAN_MS = 200, KEEP_RATE = 30;
    private final List<Track> tracks = new ArrayList<>(LIMIT);
    private final List<Pickup> pickups = new ArrayList<>();

    private record Pickup(Vec3 position, long until) {}

    static final class Track {
        private final long start;
        private final long[] times = new long[HISTORY];
        private final Vec3[] positions = new Vec3[HISTORY];
        private int next, size;
        private long last;
        private Vec3 latest;
        private boolean confirmed, seen;
        private Vec3 center;
        private double distance;

        Track(long now) { start = now; }

        Vec3 center() { return center; }
        double distance() { return distance; }

        boolean firstSight() {
            if (seen) return false;
            seen = true;
            return true;
        }

        void add(Vec3 p, long now) {
            times[next] = last = now;
            positions[next] = latest = p;
            next = (next + 1) % HISTORY;
            if (size < HISTORY) size++;
        }

        boolean ready(long now, Vec3 feet) {
            long age = now - start;
            if (age < SAMPLE_MS || now - last >= SILENT_MS) return false;
            int count = 0;
            while (count < size && times[(next + HISTORY - count - 1) % HISTORY] > now - 1000) count++;
            double rate = 1000.0 * count / Math.min(age, 1000);
            confirmed = confirmed ? rate >= KEEP_RATE : rate >= MIN_RATE && rate <= MAX_RATE;
            if (!confirmed) return false;
            center = mean().add(0, CENTER_HEIGHT, 0);
            distance = center.distanceTo(feet);
            return true;
        }

        // Anchor the window at the newest packet so short pauses hold the last position.
        Vec3 mean() {
            double x = 0, y = 0, z = 0;
            int n = 0;
            while (n < size) {
                int i = (next + HISTORY - n - 1) % HISTORY;
                if (times[i] <= last - MEAN_MS) break;
                Vec3 p = positions[i];
                x += p.x();
                y += p.y();
                z += p.z();
                n++;
            }
            return new Vec3(x / n, y / n, z / n);
        }
    }

    void packet(Vec3 p, Vec3 feet, boolean alwaysShow, long now) {
        if (!alwaysShow && p.distanceTo(feet) > 32) return;
        for (int i = pickups.size() - 1; i >= 0; i--) {
            Pickup pickup = pickups.get(i);
            if (now >= pickup.until()) pickups.remove(i);
            else if (p.distanceTo(pickup.position()) <= 1.5) return;
        }
        Track nearest = null;
        double best = JOIN;
        for (int i = tracks.size() - 1; i >= 0; i--) {
            Track track = tracks.get(i);
            if (now - track.last >= FORGET_MS) {
                tracks.remove(i);
                continue;
            }
            double d = p.distanceTo(track.latest);
            // At the midpoint prefer the track that has waited longer for an update.
            if (d < best || (d == best && (nearest == null || track.last < nearest.last))) {
                nearest = track;
                best = d;
            }
        }
        if (nearest == null) {
            if (tracks.size() == LIMIT) {
                int victim = 0;
                while (victim < LIMIT && tracks.get(victim).confirmed) victim++;
                tracks.remove(victim == LIMIT ? 0 : victim);
            }
            nearest = new Track(now);
            tracks.add(nearest);
        }
        nearest.add(p, now);
    }

    List<Track> candidates(long now, Vec3 feet, double range) {
        tracks.removeIf(t -> now - t.last >= FORGET_MS);
        pickups.removeIf(p -> now >= p.until());
        if (tracks.isEmpty()) return List.of();
        var result = new ArrayList<Track>();
        for (Track t : tracks) {
            if (t.ready(now, feet) && t.distance <= range) result.add(t);
        }
        result.sort(Comparator.comparingDouble(Track::distance));
        return result;
    }

    void picked(Vec3 feet, long now) {
        Track nearest = null;
        double best = 6;
        for (Track t : tracks) {
            if (!t.confirmed || now - t.last >= FORGET_MS) continue;
            double d = t.mean().distanceTo(feet);
            if (d <= best) {
                nearest = t;
                best = d;
            }
        }
        if (nearest != null) {
            tracks.remove(nearest);
            pickups.add(new Pickup(nearest.mean(), now + 500));
        }
    }

    int size() { return tracks.size(); }

    void clear() {
        tracks.clear();
        pickups.clear();
    }
}
