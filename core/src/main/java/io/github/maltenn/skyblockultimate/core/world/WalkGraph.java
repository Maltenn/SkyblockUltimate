package io.github.maltenn.skyblockultimate.core.world;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Walked places of one island and the steps between them, in primitive arrays with a fixed ceiling. */
final class WalkGraph {
    static final int LIMIT = 6000;
    static final int DEGREE = 8;
    /** The most a file can hold, for a sanity check before reading it. */
    static final int BYTES = 13 + LIMIT * (11 + 2 * DEGREE) + 8;
    /** Blocks from the middle of the map that fit the stored form. */
    static final int EDGE = 4000;
    private static final int MAGIC = 0x53425550;
    private static final int UNIT = 8;
    private static final int CELL = 4;
    private static final int BUCKETS = 4096;

    private final int limit;
    private double[] x = new double[256], y = new double[256], z = new double[256];
    private int[] seen = new int[256];
    private short[] links = new short[256 * DEGREE];
    private int[] chain = new int[256];
    private final int[] buckets = new int[BUCKETS];
    private int size;
    private int stamp;
    private long version;
    private int trims;
    private int[] moved = new int[0];

    WalkGraph() {
        this(LIMIT);
    }

    WalkGraph(int limit) {
        this.limit = limit;
        Arrays.fill(buckets, -1);
        Arrays.fill(links, (short) -1);
    }

    /** For searching ways on another thread. It finds no place by position and is never changed. */
    private WalkGraph(WalkGraph of) {
        this(of.limit);
        size = of.size;
        x = Arrays.copyOf(of.x, size);
        y = Arrays.copyOf(of.y, size);
        z = Arrays.copyOf(of.z, size);
        links = Arrays.copyOf(of.links, size * DEGREE);
        trims = of.trims;
    }

    WalkGraph copy() { return new WalkGraph(this); }

    int size() { return size; }
    double x(int node) { return x[node]; }
    double y(int node) { return y[node]; }
    double z(int node) { return z[node]; }
    /** Changes with every new or lost place and step. */
    long version() { return version; }
    /** Changes when places got new numbers. */
    int trims() { return trims; }
    /** By old number: the number since the last trim, or -1 for a dropped place. */
    int[] moved() { return moved; }
    int limit() { return limit; }

    /** A copy of all positions, for work on another thread. */
    double[][] places() {
        return new double[][] {Arrays.copyOf(x, size), Arrays.copyOf(y, size), Arrays.copyOf(z, size)};
    }

    static boolean fits(double x, double y, double z) {
        return Math.abs(x) < EDGE && Math.abs(y) < EDGE && Math.abs(z) < EDGE;
    }

    /** The far end of a step out of this node, or -1. Used slots come first. */
    int link(int node, int slot) { return links[node * DEGREE + slot]; }

    boolean linked(int from, int to) { return slot(from, to) >= 0; }

    /** Room to come from one more side and go on to another. */
    private boolean room(int node) { return links[node * DEGREE + DEGREE - 2] < 0; }

    int add(double px, double py, double pz) {
        if (size == limit) throw new IllegalStateException("full");
        if (size == x.length) grow();
        int node = size++;
        x[node] = Math.rint(px * UNIT) / UNIT;
        y[node] = Math.rint(py * UNIT) / UNIT;
        z[node] = Math.rint(pz * UNIT) / UNIT;
        int bucket = bucket(cell(x[node]), cell(z[node]));
        chain[node] = buckets[bucket];
        buckets[bucket] = node;
        touch(node);
        version++;
        return node;
    }

    private void grow() {
        int next = Math.min(limit, x.length * 2);
        x = Arrays.copyOf(x, next);
        y = Arrays.copyOf(y, next);
        z = Arrays.copyOf(z, next);
        seen = Arrays.copyOf(seen, next);
        chain = Arrays.copyOf(chain, next);
        int used = links.length;
        links = Arrays.copyOf(links, next * DEGREE);
        Arrays.fill(links, used, links.length, (short) -1);
    }

    void touch(int node) { seen[node] = ++stamp; }

    /** False when there was no room for it. */
    boolean connect(int from, int to) {
        if (from == to || linked(from, to)) return true;
        for (int at = from * DEGREE, end = at + DEGREE; at < end; at++) {
            if (links[at] < 0) {
                links[at] = (short) to;
                version++;
                return true;
            }
        }
        return false;
    }

    void cut(int from, int to) {
        int slot = slot(from, to);
        if (slot < 0) return;
        int last = from * DEGREE + DEGREE - 1;
        System.arraycopy(links, slot + 1, links, slot, last - slot);
        links[last] = -1;
        version++;
    }

    private int slot(int from, int to) {
        for (int at = from * DEGREE, end = at + DEGREE; at < end && links[at] >= 0; at++) {
            if (links[at] == to) return at;
        }
        return -1;
    }

    /** The nearest node with room for more steps inside a flat cylinder, or -1. */
    int near(double px, double py, double pz, double radius, double height, int except) {
        int found = -1;
        double best = radius * radius;
        for (int cx = cell(px - radius); cx <= cell(px + radius); cx++) {
            for (int cz = cell(pz - radius); cz <= cell(pz + radius); cz++) {
                for (int n = buckets[bucket(cx, cz)]; n >= 0; n = chain[n]) {
                    if (n == except || Math.abs(y[n] - py) > height || !room(n)) continue;
                    double dx = x[n] - px, dz = z[n] - pz, d = dx * dx + dz * dz;
                    if (d <= best) {
                        best = d;
                        found = n;
                    }
                }
            }
        }
        return found;
    }

    double distance(int a, int b) { return distance(a, x[b], y[b], z[b]); }

    /** With no height given (NaN) only the ground distance counts. */
    double distance(int node, double px, double py, double pz) {
        double dx = x[node] - px, dy = Double.isNaN(py) ? 0 : y[node] - py, dz = z[node] - pz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Every stretch once, whichever ways it can be walked. */
    double length() {
        double sum = 0;
        for (int a = 0; a < size; a++) {
            for (int s = 0; s < DEGREE && link(a, s) >= 0; s++) {
                int b = link(a, s);
                if (a < b || !linked(b, a)) sum += distance(a, b);
            }
        }
        return sum;
    }

    /** Drops the tenth that was walked longest ago. Returns where one node went, or -1. */
    int trim(int follow) {
        int[] order = Arrays.copyOf(seen, size);
        Arrays.sort(order);
        int oldest = order[size / 10];
        moved = new int[size];
        int kept = 0;
        for (int n = 0; n < size; n++) moved[n] = seen[n] <= oldest ? -1 : kept++;
        Arrays.fill(buckets, -1);
        for (int n = 0; n < size; n++) {
            int to = moved[n];
            if (to < 0) continue;
            x[to] = x[n];
            y[to] = y[n];
            z[to] = z[n];
            seen[to] = seen[n];
            // to <= n, so slots are only written after they were read.
            int out = to * DEGREE;
            for (int s = 0; s < DEGREE; s++) {
                int far = links[n * DEGREE + s];
                if (far >= 0 && moved[far] >= 0) links[out++] = (short) moved[far];
            }
            Arrays.fill(links, out, to * DEGREE + DEGREE, (short) -1);
            int bucket = bucket(cell(x[to]), cell(z[to]));
            chain[to] = buckets[bucket];
            buckets[bucket] = to;
        }
        Arrays.fill(links, kept * DEGREE, size * DEGREE, (short) -1);
        size = kept;
        trims++;
        version++;
        return follow < 0 ? -1 : moved[follow];
    }

    byte[] encode() {
        ByteBuffer out = ByteBuffer.allocate(13 + size * (11 + 2 * DEGREE) + 8);
        out.putInt(MAGIC).put((byte) 1).putInt(size).putInt(stamp);
        for (int n = 0; n < size; n++) {
            out.putShort((short) (x[n] * UNIT)).putShort((short) (y[n] * UNIT)).putShort((short) (z[n] * UNIT)).putInt(seen[n]);
            int count = 0;
            while (count < DEGREE && link(n, count) >= 0) count++;
            out.put((byte) count);
            for (int s = 0; s < count; s++) out.putShort((short) link(n, s));
        }
        CRC32 sum = new CRC32();
        sum.update(out.array(), 0, out.position());
        out.putLong(sum.getValue());
        return Arrays.copyOf(out.array(), out.position());
    }

    /** Null when the content is damaged or from another version. */
    static WalkGraph decode(byte[] bytes) {
        if (bytes.length < 21 || bytes.length > BYTES) return null;
        CRC32 sum = new CRC32();
        sum.update(bytes, 0, bytes.length - 8);
        ByteBuffer in = ByteBuffer.wrap(bytes);
        if (in.getLong(bytes.length - 8) != sum.getValue() || in.getInt() != MAGIC || in.get() != 1) return null;
        int count = in.getInt();
        if (count < 0 || count > LIMIT) return null;
        var graph = new WalkGraph();
        int newest = in.getInt();
        try {
            // Places first: a step may lead to a later one.
            int start = in.position();
            for (int n = 0; n < count; n++) {
                graph.add(in.getShort() / (double) UNIT, in.getShort() / (double) UNIT, in.getShort() / (double) UNIT);
                graph.seen[n] = in.getInt();
                in.position(in.position() + 1 + 2 * steps(in.get(in.position())));
            }
            in.position(start);
            for (int n = 0; n < count; n++) {
                in.position(in.position() + 10);
                for (int left = in.get(); left > 0; left--) {
                    int far = in.getShort();
                    if (far < 0 || far >= count) return null;
                    graph.connect(n, far);
                }
            }
        } catch (BufferUnderflowException | IllegalArgumentException | IndexOutOfBoundsException e) {
            return null;
        }
        graph.stamp = newest;
        return graph;
    }

    private static int steps(byte count) {
        if (count < 0 || count > DEGREE) throw new IllegalArgumentException("steps");
        return count;
    }

    private static int cell(double at) { return Math.floorDiv((int) Math.floor(at), CELL); }

    private static int bucket(int cx, int cz) { return (cx * 0x9e3779b9 ^ cz * 0x85ebca6b) >>> 20; }
}
