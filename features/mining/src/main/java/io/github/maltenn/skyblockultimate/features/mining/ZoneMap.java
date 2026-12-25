package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.HollowsZone.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

final class ZoneMap {
    static final double LOW = 202, HIGH = 824, CENTER = 513;
    /**
     * From the middle to a side of the Nucleus until the player has crossed it. Area points of SkyHanni-REPO's island
     * graph (MIT, CRYSTAL_HOLLOWS.json, commit cf1cf3a7) lie inside at 476 and 550 and outside at 469 and 556, on all
     * four corners. With equal sides that puts a side 37 to 43 blocks from the middle.
     */
    static final double NUCLEUS_SIDE = 40, NUCLEUS_ERROR = 3;
    private static final double UNKNOWN = Double.NaN;
    private final Seam x = new Seam("x", CENTER), z = new Seam("z", CENTER), floor = new Seam("floor", 64);
    private final Edge west = new Edge("west", -1), east = new Edge("east", 1);
    private final Edge north = new Edge("north", -1), south = new Edge("south", 1);
    private final List<Edge> edges = List.of(west, east, north, south);
    private final List<Bounds> entries = List.of(x, z, floor, west, east, north, south);
    private boolean dirty;
    private long version;

    static boolean inside(Vec3 p) {
        return p != null && p.x() >= LOW && p.x() <= HIGH && p.z() >= LOW && p.z() <= HIGH
                && p.y() >= 31 && p.y() <= 189;
    }

    private abstract class Bounds {
        final String name;
        double a = UNKNOWN, b = UNKNOWN;

        Bounds(String name) {
            this.name = name;
        }

        abstract double line();
        abstract boolean valid(double first, double second);

        void set(double first, double second) {
            if (Double.compare(a, first) == 0 && Double.compare(b, second) == 0) return;
            double old = line();
            a = first;
            b = second;
            dirty = true;
            if (Double.compare(old, line()) != 0) version++;
        }
    }

    private final class Seam extends Bounds {
        final double start;
        int count;
        long last;
        double candidate;
        boolean lowCandidate;

        Seam(String name, double start) {
            super(name);
            this.start = start;
        }

        @Override boolean valid(double lo, double hi) {
            return !(lo >= hi || lo > start + 8 || hi < start - 8);
        }

        @Override double line() {
            if (!(a >= start || b < start)) return start;
            if (b - a <= 4) return (a + b) / 2;
            return a >= start ? a + .5 : b - .5;
        }

        void observe(double value, boolean low, long time) {
            if (low ? value <= a : value >= b) return;
            if (low != (value < line())) {
                if (Math.abs(value - start) > 8) return;
                if (count != 0 && lowCandidate != low) count = 0;
                if (count != 0 && time - last < 1000) return;
                candidate = count == 0 ? value : low ? Math.min(candidate, value) : Math.max(candidate, value);
                last = time;
                lowCandidate = low;
                if (++count < 3) return;
                value = candidate;
                count = 0;
            }
            double lo = low ? value : a, hi = low ? b : value;
            if (lo >= hi) set(UNKNOWN, UNKNOWN);
            else set(lo, hi);
        }
    }

    private final class Edge extends Bounds {
        final int sign;

        Edge(String name, int sign) {
            super(name);
            this.sign = sign;
        }

        @Override boolean valid(double in, double out) {
            return !(Math.abs(in - CENTER) > 100 || sign * (out - in) <= 0
                    || sign * (out - CENTER) <= 0);
        }

        @Override double line() {
            if (pinned()) return (a + b) / 2;
            double line = CENTER + sign * NUCLEUS_SIDE;
            // Where the player was inside or outside counts more.
            if (sign * (line - b) >= 0) line = b - sign * .5;
            if (sign * (line - a) <= 0) line = a + sign * .5;
            return line;
        }

        /** The player crossed it. Otherwise the line is an estimate. */
        boolean pinned() {
            return Math.abs(b - a) <= 4;
        }

        /** Two blocks clear of this side, seen from the middle. */
        boolean clear(double value) {
            double sure = Double.isNaN(a) ? CENTER + sign * (NUCLEUS_SIDE - NUCLEUS_ERROR) : a;
            return sign * (sure - value) >= 2;
        }

        void extend(double value) {
            if (sign * (value - a) <= 0) return;
            if (sign * (value - b) >= 0) set(UNKNOWN, UNKNOWN);
            else set(value, b);
        }

        void outside(double value) {
            if (sign * (value - b) >= 0) return;
            if (sign * (value - a) <= 0) set(UNKNOWN, UNKNOWN);
            else set(a, value);
        }
    }

    void learn(HollowsZone zone, Vec3 p, long time) {
        if (!inside(p) || zone == null) return;
        if (zone == NUCLEUS) {
            if (Math.abs(p.x() - CENTER) > 100 || Math.abs(p.z() - CENTER) > 100) return;
            west.extend(p.x());
            east.extend(p.x());
            north.extend(p.z());
            south.extend(p.z());
            return;
        }
        floor.observe(p.y(), zone == MAGMA, time);
        if (zone == MAGMA) return;
        boolean left = zone == JUNGLE || zone == GOBLIN;
        boolean top = zone == JUNGLE || zone == MITHRIL;
        x.observe(p.x(), left, time);
        z.observe(p.z(), top, time);
        if (north.clear(p.z()) && south.clear(p.z())) (left ? west : east).outside(p.x());
        if (west.clear(p.x()) && east.clear(p.x())) (top ? north : south).outside(p.z());
    }

    int sides() {
        int count = 0;
        for (Edge edge : edges) if (edge.pinned()) count++;
        return count;
    }

    long version() { return version; }
    boolean changed() { return dirty; }

    String save() {
        StringJoiner text = new StringJoiner(";");
        for (Bounds e : entries) text.add(e.name + "|" + format(e.a) + "|" + format(e.b));
        dirty = false;
        return text.toString();
    }

    private static String format(double value) {
        return Double.isNaN(value) ? "" : String.format(Locale.ROOT, "%.2f", value);
    }

    private static double parse(String field, boolean vertical) {
        if (field.isEmpty()) return UNKNOWN;
        double d = Double.parseDouble(field);
        if (!(vertical ? d >= 31 && d <= 189 : d >= LOW && d <= HIGH)) throw new NumberFormatException();
        return d;
    }

    void load(String text) {
        for (Bounds e : entries) e.set(UNKNOWN, UNKNOWN);
        x.count = z.count = floor.count = 0;
        for (String part : text.split(";")) {
            String[] fields = part.split("[|]", -1);
            if (fields.length != 3) continue;
            for (Bounds e : entries) {
                if (!fields[0].equals(e.name)) continue;
                try {
                    double a = parse(fields[1], e == floor), b = parse(fields[2], e == floor);
                    if (e.valid(a, b)) e.set(a, b);
                } catch (NumberFormatException ignored) {
                    // A damaged entry does not invalidate the other six.
                }
            }
        }
        dirty = false;
    }

    HollowsZone zoneAt(Vec3 p) {
        return p.y() < floor.line() ? MAGMA : topZone(p.x(), p.z());
    }

    double floorY() { return floor.line(); }

    HollowsZone topZone(double px, double pz) {
        if (px >= west.line() && px < east.line()
                && pz >= north.line() && pz < south.line()) return NUCLEUS;
        return quadrant(px < x.line(), pz < z.line());
    }

    static HollowsZone quadrant(boolean left, boolean top) {
        return left ? top ? JUNGLE : GOBLIN : top ? MITHRIL : PRECURSOR;
    }

    record Corners(HollowsZone zone, Vec3 at) {}

    /** The four zones of the top layer, each just inside its corner of the Nucleus. */
    List<Corners> corners(double y) {
        List<Corners> list = new ArrayList<>(4);
        for (boolean left : List.of(true, false)) {
            for (boolean top : List.of(true, false)) {
                list.add(new Corners(quadrant(left, top), new Vec3(left ? west.line() + 3 : east.line() - 3, y,
                        top ? north.line() + 3 : south.line() - 3)));
            }
        }
        return list;
    }

    // Plane coordinates are z/y on an x wall, x/y on a z wall and x/z on the floor.
    record Border(Rect rect, Vec3 point, double distance) {
        HollowsZone zone() { return rect.zone; }
        String side() { return rect.side; }
        double plane() { return rect.plane; }
        double minV() { return rect.minV; }
        double maxU() { return rect.maxU; }
        boolean horizontal() { return rect.horizontal(); }
    }

    // A quadrant's floor is L-shaped: the Nucleus has its corner.
    record Corner(double x, double z, boolean west, boolean north) {
        boolean cutsX(double u) { return west ? u > x : u < x; }
        boolean cutsZ(double v) { return north ? v > z : v < z; }
    }

    record Rect(HollowsZone zone, String side, double plane, double minU, double maxU,
                double minV, double maxV, Corner corner, boolean estimate) {
        Vec3 nearest(double u, double v) {
            u = Math.clamp(u, minU, maxU);
            v = Math.clamp(v, minV, maxV);
            if (corner != null && corner.cutsX(u) && corner.cutsZ(v)) {
                if (Math.abs(u - corner.x) < Math.abs(v - corner.z)) u = corner.x;
                else v = corner.z;
            }
            return at(u, v, 0);
        }

        boolean horizontal() { return side.equals("up") || side.equals("down"); }
        boolean acrossX() { return side.equals("east") || side.equals("west"); }

        Vec3 at(double u, double v, double offset) {
            double normal = plane + offset;
            if (horizontal()) return new Vec3(u, normal, v);
            return acrossX() ? new Vec3(normal, v, u) : new Vec3(u, v, normal);
        }

        double u(Vec3 p) { return acrossX() ? p.z() : p.x(); }
        double v(Vec3 p) { return horizontal() ? p.z() : p.y(); }
        double normal(Vec3 p) { return horizontal() ? p.y() : acrossX() ? p.x() : p.z(); }
    }

    private static void add(List<Border> list, Vec3 p, HollowsZone zone, String side, double plane,
                            double u0, double u1, double v0, double v1, boolean estimate) {
        if (!(u0 < u1 && v0 < v1)) return;
        add(list, p, new Rect(zone, side, plane, u0, u1, v0, v1, null, estimate));
    }

    private static void add(List<Border> list, Vec3 p, Rect rect) {
        Vec3 point = rect.nearest(rect.u(p), rect.v(p));
        list.add(new Border(rect, point, point.distanceTo(p)));
    }

    List<Border> borders(Vec3 p, HollowsZone here) {
        List<Border> list = new ArrayList<>();
        double f = floor.line(), cx = x.line(), cz = z.line();
        if (here == MAGMA) {
            add(list, p, topZone(p.x(), p.z()), "up", f, LOW, HIGH, LOW, HIGH, false);
        } else if (here == NUCLEUS) {
            for (Edge edge : edges) {
                boolean acrossX = edge == west || edge == east;
                double start = acrossX ? north.line() : west.line();
                double end = acrossX ? south.line() : east.line();
                double split = acrossX ? cz : cx;
                for (boolean low : List.of(true, false)) {
                    var zone = acrossX ? quadrant(edge == west, low) : quadrant(low, edge == north);
                    add(list, p, zone, edge.name, edge.line(), low ? start : Math.max(start, split),
                            low ? Math.min(end, split) : end, f, 189, !edge.pinned());
                }
            }
            add(list, p, MAGMA, "down", f, west.line(), east.line(), north.line(), south.line(), false);
        } else {
            boolean left = here == JUNGLE || here == GOBLIN;
            boolean top = here == JUNGLE || here == MITHRIL;
            Edge ex = left ? west : east, ez = top ? north : south;
            String dx = left ? "east" : "west", dz = top ? "south" : "north";
            double x0 = left ? LOW : cx, x1 = left ? cx : HIGH;
            double z0 = top ? LOW : cz, z1 = top ? cz : HIGH;
            double endX = Math.clamp(ex.line(), x0, x1), endZ = Math.clamp(ez.line(), z0, z1);
            add(list, p, quadrant(!left, top), dx, cx, top ? z0 : endZ, top ? endZ : z1, f, 189, false);
            add(list, p, quadrant(left, !top), dz, cz, left ? x0 : endX, left ? endX : x1, f, 189, false);
            add(list, p, NUCLEUS, dx, ex.line(), Math.max(z0, north.line()), Math.min(z1, south.line()), f, 189, !ex.pinned());
            add(list, p, NUCLEUS, dz, ez.line(), Math.max(x0, west.line()), Math.min(x1, east.line()), f, 189, !ez.pinned());
            add(list, p, new Rect(MAGMA, "down", f, x0, x1, z0, z1, new Corner(endX, endZ, left, top), false));
        }
        list.sort(Comparator.comparingDouble(Border::distance));
        return list;
    }
}
