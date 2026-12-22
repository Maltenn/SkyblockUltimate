package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;

/** Client-thread samples. All limits here are our estimates, pending live measurements. */
final class WormholeRead {
    private static final int LIMIT = 4, SAMPLES = 96, MIN_PACKETS = 8;
    private static final long WINDOW = 10_000, SILENCE = 4_000, SPAN = 1_000, INTERVAL = 500;
    private static final double JOIN = 4.25, HEIGHT = 4, OUTLIER = 5, MIN_RADIUS = 1, MAX_RADIUS = 5;
    private static final double HOOK_HEIGHT = 3;
    static final double INSIDE = .25;

    static final class Spot {
        private final Vec3[] points = new Vec3[SAMPLES];
        private final long[] times = new long[SAMPLES];
        private int start, size;
        private long last;
        long id, confirmedAt;
        Vec3 centre;
        double radius;
        boolean confirmed, fresh;

        private void add(Vec3 point, long time) {
            int i = (start + size) % SAMPLES;
            points[i] = point;
            times[i] = last = time;
            if (size < SAMPLES) size++;
            else start = (start + 1) % SAMPLES;
        }

        private void trim(long now) {
            while (size > 0 && now - times[start] > WINDOW) {
                start = (start + 1) % SAMPLES;
                size--;
            }
        }

        double edge(Vec3 hook) {
            if (hook == null || Math.abs(hook.y() - centre.y()) > HOOK_HEIGHT) return Double.POSITIVE_INFINITY;
            return Math.max(0, Math.hypot(hook.x() - centre.x(), hook.z() - centre.z()) - radius);
        }
    }

    final Spot[] spots = new Spot[LIMIT];
    private final double[] xs = new double[SAMPLES], zs = new double[SAMPLES], ys = new double[SAMPLES];
    private long sequence, nextMeasure;
    private boolean changed;

    WormholeRead() {
        Arrays.setAll(spots, i -> new Spot());
    }

    void accept(Vec3 point, long time) {
        Spot nearest = null, oldest = spots[0];
        double best = JOIN * JOIN;
        for (Spot s : spots) {
            if (s.size == 0 || oldest.size != 0 && s.last < oldest.last) oldest = s;
            if (s.size == 0 || time - s.last >= SILENCE || Math.abs(s.centre.y() - point.y()) > HEIGHT) continue;
            double dx = point.x() - s.centre.x(), dz = point.z() - s.centre.z();
            double d = dx * dx + dz * dz;
            if (d <= best) {
                best = d;
                nearest = s;
            }
        }
        if (nearest == null) {
            nearest = oldest;
            changed |= nearest.confirmed;
            nearest.id = ++sequence;
            nearest.size = 0;
            nearest.confirmed = nearest.fresh = false;
            nearest.centre = point;
        }
        nearest.add(point, time);
    }

    void remove(long id) {
        for (Spot s : spots) if (s.id == id) {
            s.size = 0;
            s.confirmed = s.fresh = false;
        }
    }

    boolean update(long now) {
        for (Spot s : spots) {
            if (s.size > 0 && now - s.last >= SILENCE) {
                changed |= s.confirmed;
                remove(s.id);
            }
        }
        if (now >= nextMeasure) measureAll(now);
        boolean result = changed;
        changed = false;
        return result;
    }

    private void measureAll(long now) {
        nextMeasure = now + INTERVAL;
        for (Spot s : spots) s.trim(now);
        // The first point may be on the rim. Opposite arcs can start separate
        // candidates before we know the centre. Only reunite unconfirmed arcs
        // when every point fits the same join gate around their combined extent.
        for (Spot s : spots) {
            if (s.size == 0 || s.confirmed) continue;
            for (Spot other : spots) {
                if (other == s || other.confirmed || other.size == 0 || s.size + other.size > SAMPLES) continue;
                if (Math.abs(s.centre.y() - other.centre.y()) > HEIGHT
                        || s.centre.distanceTo(other.centre) > 2 * JOIN) continue;
                if (fits(s, other)) combine(s, other);
            }
        }
        for (Spot s : spots) if (s.size > 0) measure(s, now);
    }

    private boolean fits(Spot a, Spot b) {
        int n = a.size + b.size;
        if (n < MIN_PACKETS) return false;
        double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY;
        double minZ = minX, maxZ = maxX;
        for (int i = 0; i < n; i++) {
            Spot s = i < a.size ? a : b;
            Vec3 p = s.points[(s.start + (s == a ? i : i - a.size)) % SAMPLES];
            xs[i] = p.x();
            zs[i] = p.z();
            minX = Math.min(minX, p.x());
            maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z());
            maxZ = Math.max(maxZ, p.z());
        }
        if (minX == maxX || minZ == maxZ) return false;
        for (int i = 0; i < n; i++)
            if (Math.hypot(xs[i] - (minX + maxX) / 2, zs[i] - (minZ + maxZ) / 2) > JOIN) return false;
        return true;
    }

    private final Spot scratch = new Spot();

    private void combine(Spot a, Spot b) {
        scratch.start = scratch.size = 0;
        while (a.size + b.size > 0) {
            Spot s = b.size == 0 || a.size > 0 && a.times[a.start] <= b.times[b.start] ? a : b;
            scratch.add(s.points[s.start], s.times[s.start]);
            s.start = (s.start + 1) % SAMPLES;
            s.size--;
        }
        for (int i = 0; i < scratch.size; i++) a.add(scratch.points[i], scratch.times[i]);
    }

    private static double median(double[] values, int n) {
        Arrays.sort(values, 0, n);
        return (values[(n - 1) / 2] + values[n / 2]) / 2;
    }

    // A single packet beyond the rounded rim must not drag a confirmed ring.
    // Include it again as soon as a second sample supports expansion.
    private static int isolated(Spot s) {
        if (!s.confirmed) return -1;
        int candidate = -1;
        for (int i = 0; i < s.size; i++) {
            int index = (s.start + i) % SAMPLES;
            Vec3 p = s.points[index];
            if (Math.hypot(p.x() - s.centre.x(), p.z() - s.centre.z()) <= s.radius + INSIDE) continue;
            if (candidate >= 0) return -1;
            candidate = index;
        }
        return candidate;
    }

    private void measure(Spot s, long now) {
        for (int i = 0; i < s.size; i++) {
            Vec3 p = s.points[(s.start + i) % SAMPLES];
            xs[i] = p.x();
            zs[i] = p.z();
        }
        double x = median(xs, s.size), z = median(zs, s.size);
        int stray = isolated(s);
        double left = Double.POSITIVE_INFINITY, right = Double.NEGATIVE_INFINITY;
        double near = left, far = right;
        int n = 0;
        long first = 0, last = 0;
        for (int i = 0; i < s.size; i++) {
            int index = (s.start + i) % SAMPLES;
            if (index == stray) continue;
            Vec3 p = s.points[index];
            if (Math.hypot(p.x() - x, p.z() - z) > OUTLIER) continue;
            if (n == 0) first = s.times[index];
            last = s.times[index];
            ys[n++] = p.y();
            left = Math.min(left, p.x());
            right = Math.max(right, p.x());
            near = Math.min(near, p.z());
            far = Math.max(far, p.z());
        }
        if (n == 0) return;
        Vec3 centre = new Vec3((left + right) / 2, median(ys, n), (near + far) / 2);
        double radius = Math.clamp(Math.round(Math.max(right - left, far - near)) / 2.0, MIN_RADIUS, MAX_RADIUS);
        changed |= s.confirmed && (!centre.equals(s.centre) || radius != s.radius);
        s.centre = centre;
        s.radius = radius;
        if (!s.confirmed && n >= MIN_PACKETS && last - first >= SPAN) {
            changed = true;
            s.confirmedAt = now;
            s.confirmed = s.fresh = true;
        }
    }
}
