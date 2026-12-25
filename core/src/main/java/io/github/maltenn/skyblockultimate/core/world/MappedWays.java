package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.core.data.WayFix;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;

/**
 * The ways of one island that come with the mod: places at foot height and the steps between them, each step in the
 * directions the source gives. Never changes after loading. Built by {@code tools/world/build_ways.py}.
 */
final class MappedWays {
    private static final String ROOT = "/skyblockultimate/ways/", HEAD = "SBU ways 1.";
    static final int FORTH = 1, BACK = 2, LEAP = 4;
    private static final int CELL = 8, BUCKETS = 2048;
    /** What a leap counts as: it is quick, but the player has to look for the pad. */
    private static final double LEAP_COST = 10;

    /** The steps closest to a point, nearest first. Filled in place. */
    static final class Near {
        final int[] step = new int[4];
        /** Blocks beside the step, and how far along it that is, 0 to 1. */
        final double[] beside = new double[4], along = new double[4];
        int count;
    }

    private final int size;
    private final int[] x, y, z;
    /** Steps out of a place lie together: first[n] until first[n + 1]. */
    private final int[] first, from, to, twin, part;
    private final double[] length, cost;
    private final boolean[] leap;
    private final int[] cells, inCell;

    private MappedWays(ByteBuffer in, List<WayFix> fixes) {
        int size = number(in);
        int[][] places = new int[3][size];
        for (int[] axis : places) {
            int last = 0;
            for (int n = 0; n < size; n++) {
                int step = number(in);
                axis[n] = last += (step & 1) == 0 ? step >> 1 : -(step + 1 >> 1);
            }
        }
        int pairs = number(in);
        int[] a = new int[pairs], b = new int[pairs], flags = new int[pairs], extra = new int[pairs];
        int last = 0;
        for (int i = 0; i < pairs; i++) a[i] = last += number(in);
        for (int i = 0; i < pairs; i++) b[i] = a[i] + number(in);
        for (int i = 0; i < pairs; i++) flags[i] = in.get();
        last = 0;
        for (int left = number(in); left > 0; left--) extra[last += number(in)] = number(in);
        if (!fixes.isEmpty()) {
            var fixed = new WayFixes(places, a, b, flags, extra).apply(fixes);
            places = fixed.places();
            a = fixed.a();
            b = fixed.b();
            flags = fixed.flags();
            extra = fixed.extra();
            pairs = a.length;
            size = places[0].length;
        }
        this.size = size;
        x = places[0];
        y = places[1];
        z = places[2];

        first = new int[size + 1];
        for (int i = 0; i < pairs; i++) {
            if ((flags[i] & FORTH) != 0) first[a[i] + 1]++;
            if ((flags[i] & BACK) != 0) first[b[i] + 1]++;
        }
        for (int n = 0; n < size; n++) first[n + 1] += first[n];
        int steps = first[size];
        from = new int[steps];
        to = new int[steps];
        twin = new int[steps];
        length = new double[steps];
        cost = new double[steps];
        leap = new boolean[steps];
        part = new int[size];
        Arrays.setAll(part, n -> n);
        int[] next = Arrays.copyOf(first, size);
        int[] shown = new int[pairs];
        for (int i = 0; i < pairs; i++) {
            int forth = (flags[i] & FORTH) != 0 ? next[a[i]]++ : -1, back = (flags[i] & BACK) != 0 ? next[b[i]]++ : -1;
            boolean jump = (flags[i] & LEAP) != 0;
            if (forth >= 0) step(forth, a[i], b[i], back, jump, extra[i]);
            if (back >= 0) step(back, b[i], a[i], forth, jump, extra[i]);
            shown[i] = forth >= 0 ? forth : back;
            part[root(a[i])] = root(b[i]);
        }
        for (int n = 0; n < size; n++) part[n] = root(n);

        int[] count = new int[BUCKETS + 1];
        for (int step : shown) cells(step, bucket -> count[bucket + 1]++);
        for (int i = 0; i < BUCKETS; i++) count[i + 1] += count[i];
        cells = count.clone();
        inCell = new int[cells[BUCKETS]];
        for (int step : shown) cells(step, bucket -> inCell[count[bucket]++] = step);
    }

    private void step(int at, int a, int b, int back, boolean jump, int extra) {
        from[at] = a;
        to[at] = b;
        twin[at] = back;
        leap[at] = jump;
        double dx = x[b] - x[a], dy = y[b] - y[a], dz = z[b] - z[a];
        length[at] = Math.sqrt(dx * dx + dy * dy + dz * dz);
        cost[at] = jump ? LEAP_COST : length[at] + extra;
    }

    private int root(int n) {
        while (part[n] != n) n = part[n] = part[part[n]];
        return n;
    }

    private interface Cell { void in(int bucket); }

    /** Every cell a step passes. Leaps and steep steps are left out: nobody stands beside them. */
    private void cells(int step, Cell use) {
        if (!level(step)) return;
        int a = from[step], b = to[step];
        int x1 = Math.floorDiv(Math.min(x[a], x[b]), CELL), x2 = Math.floorDiv(Math.max(x[a], x[b]), CELL);
        int z1 = Math.floorDiv(Math.min(z[a], z[b]), CELL), z2 = Math.floorDiv(Math.max(z[a], z[b]), CELL);
        double reach = CELL * 0.75;
        for (int cx = x1; cx <= x2; cx++) {
            for (int cz = z1; cz <= z2; cz++) {
                double px = (cx + 0.5) * CELL, pz = (cz + 0.5) * CELL, t = along(step, px, pz);
                if (Math.hypot(px - at(a, b, t, x), pz - at(a, b, t, z)) <= reach) use.in(bucket(cx, cz));
            }
        }
    }

    private static double at(int a, int b, double t, int[] axis) { return axis[a] + 0.5 + (axis[b] - axis[a]) * t; }

    private double along(int step, double px, double pz) {
        int a = from[step], b = to[step];
        double dx = x[b] - x[a], dz = z[b] - z[a], flat = dx * dx + dz * dz;
        return flat == 0 ? 0 : Math.clamp(((px - x[a] - 0.5) * dx + (pz - z[a] - 0.5) * dz) / flat, 0, 1);
    }

    /** Null when the game has none for this island. */
    static MappedWays load(String island) throws IOException {
        return load(island, List.of());
    }

    static MappedWays load(String island, List<WayFix> fixes) throws IOException {
        try (InputStream in = MappedWays.class.getResourceAsStream(ROOT + island + ".bin")) {
            return in == null ? null : decode(in.readAllBytes(), fixes);
        }
    }

    static MappedWays decode(byte[] bytes) throws IOException {
        return decode(bytes, List.of());
    }

    static MappedWays decode(byte[] bytes, List<WayFix> fixes) throws IOException {
        int text = 0;
        while (text < bytes.length && bytes[text] != '\n') text++;
        if (bytes.length < text + 5 || !new String(bytes, 0, text, java.nio.charset.StandardCharsets.US_ASCII).startsWith(HEAD)) {
            throw new IOException("not a file of ways");
        }
        CRC32 sum = new CRC32();
        sum.update(bytes, 0, bytes.length - 4);
        ByteBuffer in = ByteBuffer.wrap(bytes);
        if (in.getInt(bytes.length - 4) != (int) sum.getValue()) throw new IOException("damaged");
        try {
            return new MappedWays(in.position(text + 1).limit(bytes.length - 4), fixes);
        } catch (RuntimeException e) {
            throw new IOException("damaged", e);
        }
    }

    private static int number(ByteBuffer in) {
        int value = 0;
        for (int shift = 0; ; shift += 7) {
            byte next = in.get();
            value |= (next & 127) << shift;
            if (next >= 0) return value;
        }
    }

    int size() { return size; }
    int steps() { return to.length; }
    double x(int place) { return x[place] + 0.5; }
    double y(int place) { return y[place]; }
    double z(int place) { return z[place] + 0.5; }
    int first(int place) { return first[place]; }
    int from(int step) { return from[step]; }
    int to(int step) { return to[step]; }
    /** The same step the other way round, or -1 when it leads one way only. */
    int twin(int step) { return twin[step]; }
    double length(int step) { return length[step]; }
    /** The length, and more where the source prefers another way. */
    double cost(int step) { return cost[step]; }
    /** From a pad to where it puts the player. */
    boolean leap(int step) { return leap[step]; }
    /** Places with the same number hang together. */
    int part(int place) { return part[place]; }

    /** Walked along the ground, not a drop, a ladder or a leap. */
    boolean level(int step) {
        int a = from[step], b = to[step];
        return !leap[step] && Math.abs(y[b] - y[a]) <= 1.2 * Math.hypot(x[b] - x[a], z[b] - z[a]) + 1;
    }

    double x(int step, double along) { return at(from[step], to[step], along, x); }
    double y(int step, double along) { return y[from[step]] + (y[to[step]] - y[from[step]]) * along; }
    double z(int step, double along) { return at(from[step], to[step], along, z); }

    double distance(int place, double px, double py, double pz) {
        double dx = x(place) - px, dy = Double.isNaN(py) ? 0 : y[place] - py, dz = z(place) - pz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Level steps that pass within this radius and height of a point; with no height given (NaN) at any. */
    void near(double px, double py, double pz, double radius, double height, Near found) {
        found.count = 0;
        for (int cx = cell(px - radius); cx <= cell(px + radius); cx++) {
            for (int cz = cell(pz - radius); cz <= cell(pz + radius); cz++) {
                int bucket = bucket(cx, cz);
                for (int i = cells[bucket]; i < cells[bucket + 1]; i++) {
                    int step = inCell[i];
                    double t = along(step, px, pz);
                    double dx = x(step, t) - px, dz = z(step, t) - pz, beside = Math.sqrt(dx * dx + dz * dz);
                    if (beside > radius || !Double.isNaN(py) && Math.abs(y(step, t) - py) > height) continue;
                    insert(found, step, beside, t);
                }
            }
        }
    }

    private static void insert(Near found, int step, double beside, double along) {
        for (int i = 0; i < found.count; i++) if (found.step[i] == step) return;
        int at = found.count;
        while (at > 0 && found.beside[at - 1] > beside) at--;
        if (at == found.step.length) return;
        if (found.count < found.step.length) found.count++;
        for (int i = found.count - 1; i > at; i--) {
            found.step[i] = found.step[i - 1];
            found.beside[i] = found.beside[i - 1];
            found.along[i] = found.along[i - 1];
        }
        found.step[at] = step;
        found.beside[at] = beside;
        found.along[at] = along;
    }

    private static int cell(double at) { return Math.floorDiv((int) Math.floor(at), CELL); }

    private static int bucket(int cx, int cz) { return (cx * 0x9e3779b9 ^ cz * 0x85ebca6b) >>> 21; }
}
