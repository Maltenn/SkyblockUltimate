package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.core.world.Footing.Kind;
import io.github.maltenn.skyblockultimate.core.world.Footing.Step;

/**
 * Turns the player's steps into a {@link WalkGraph}: a place every few blocks and at every bend, joined in
 * the order they were walked. Whatever did not come from the player's own legs ends the way here, so the
 * next one starts unconnected.
 */
final class WalkLearner {
    /** Blocks between two places on a straight stretch. */
    static final double SPACING = 3;
    /** A line between two places stays this close to the walked one. Less than half a player, so it never enters a wall. */
    private static final double BEND = 0.3, SLOPE = 1.1;
    /** Closer than this is the same spot: two sides of the thinnest wall are further apart. */
    private static final double SAME = 0.7;
    /** Up to here it is the same way when nothing stands between. */
    private static final double BESIDE = 2;
    /** What legs do in the air: a jump with a potion, a gap taken at speed, a ledge. More is a pad, a hook or a fall. */
    private static final double RISE = 2.5, GAP = 20, DROP = 10;
    /** Higher than a jump, and faster than anyone swims: a bubble column. */
    private static final double CLIMB = 1.3, CURRENT = 0.5;
    private static final int AIRBORNE = 40;
    private static final double PAUSE = 0.25;
    /** Further from the player than this, a way that is asked for begins somewhere else. */
    private static final double HERE = 4;

    private final Footing footing;
    private final double[] xs = new double[128], ys = new double[128], zs = new double[128];
    private int count;
    private WalkGraph graph;
    /** The last place on this way, and where the player really stood then. */
    private int anchor = -1;
    private double startX, startY, startZ;
    private boolean airborne;
    private int airTicks, takeoff;
    private double offX, offY, offZ, peak;
    private double lastX, lastY, lastZ;

    WalkLearner(Footing footing) {
        this.footing = footing;
    }

    /** Switches islands. Null while nothing may be learned. */
    void use(WalkGraph next) {
        graph = next;
        stop();
    }

    /** The place the player last passed on foot, or -1 when the way was interrupted. */
    int at() { return anchor; }

    /** The same for somebody standing here: -1 when that is not where the player is. */
    int at(double x, double y, double z) {
        return anchor >= 0 && square(x - lastX, z - lastZ) + (y - lastY) * (y - lastY) <= HERE * HERE ? anchor : -1;
    }

    void stop() {
        anchor = -1;
        count = 0;
        airborne = false;
    }

    /** Ends the way where the player last stood, for example at a warp. */
    private void leave() {
        int last = airborne ? takeoff : count;
        if (anchor >= 0 && last > 0) place(last - 1, false);
        stop();
    }

    void step(Step step) {
        if (graph == null) return;
        if (step.kind == Kind.CARRIED || !WalkGraph.fits(step.x, step.y, step.z)) {
            leave();
            return;
        }
        boolean ground = step.kind != Kind.AIR;
        if (anchor >= 0 && (step.placed || square(step.x - lastX, step.z - lastZ) > step.reach * step.reach
                || ground && !airborne && Math.abs(step.y - lastY) > (step.kind == Kind.HELD ? CURRENT : CLIMB))) leave();
        lastX = step.x;
        lastY = step.y;
        lastZ = step.z;
        if (anchor < 0) {
            if (ground) begin(step);
            return;
        }
        if (ground) {
            if (airborne) land(step);
            else {
                note(step.x, step.y, step.z);
                if (!along(step.x, step.y, step.z)) settle(false);
            }
        } else fly(step);
    }

    private void begin(Step step) {
        count = 0;
        airborne = false;
        int known = join(step.x, step.y, step.z);
        if (known < 0) {
            makeRoom();
            known = graph.add(step.x, step.y, step.z);
        }
        pass(known, step.x, step.y, step.z);
    }

    private void fly(Step step) {
        if (!airborne) {
            airborne = true;
            airTicks = 0;
            offX = count == 0 ? startX : xs[count - 1];
            offY = count == 0 ? startY : ys[count - 1];
            offZ = count == 0 ? startZ : zs[count - 1];
            peak = offY;
            // Leaves room for the longest flight.
            if (count > xs.length / 2) thin();
            takeoff = count;
        }
        peak = Math.max(peak, step.y);
        if (++airTicks > AIRBORNE || peak - offY > RISE || offY - step.y > DROP
                || square(step.x - offX, step.z - offZ) > GAP * GAP) {
            leave();
            return;
        }
        note(step.x, step.y, step.z);
    }

    private void land(Step step) {
        airborne = false;
        if (offY - step.y > DROP || step.y - offY > RISE) {
            leave();
            begin(step);
            return;
        }
        // A jump is drawn along the ground it started from or up to the ledge it reached, a drop along the drop.
        double top = Math.max(offY, step.y);
        for (int i = takeoff; i < count; i++) ys[i] = Math.min(ys[i], top);
        boolean down = offY - step.y > CLIMB;
        if (down && takeoff > 0) {
            // The way up to the ledge can be walked back, the drop cannot.
            place(takeoff - 1, false);
            if (anchor < 0) return;
        }
        note(step.x, step.y, step.z);
        if (!down && hopped(step.x, step.y, step.z)) return;
        settle(down);
        if (down && anchor >= 0 && count > 0) place(count - 1, true);
    }

    private void note(double x, double y, double z) {
        double px = count == 0 ? startX : xs[count - 1], py = count == 0 ? startY : ys[count - 1];
        double pz = count == 0 ? startZ : zs[count - 1];
        double dy = y - py;
        if (square(x - px, z - pz) + dy * dy < PAUSE * PAUSE) return;
        if (count == xs.length) thin();
        xs[count] = x;
        ys[count] = y;
        zs[count++] = z;
    }

    /** Bobbing in water or on a ladder never gets anywhere. All of it lies close to one line, so the end is enough. */
    private void thin() {
        xs[0] = xs[count - 1];
        ys[0] = ys[count - 1];
        zs[0] = zs[count - 1];
        count = 1;
    }

    /** Known ground: passes on to the next place as soon as it is the nearer one, so walking again adds nothing. */
    private boolean along(double x, double y, double z) {
        return along(anchor, graph.distance(anchor, x, y, z), x, y, z);
    }

    private boolean along(int from, double here, double x, double y, double z) {
        for (int s = 0; s < WalkGraph.DEGREE; s++) {
            int next = graph.link(from, s);
            if (next < 0) return false;
            double left = graph.distance(next, x, y, z);
            if (next == anchor || left >= here || left > BESIDE || Math.abs(graph.y(next) - y) > 1) continue;
            if (left > SAME && !footing.walkable(x, y, z, graph.x(next), graph.y(next), graph.z(next))) continue;
            pass(next, x, y, z);
            count = 0;
            return true;
        }
        return false;
    }

    /** A hop can pass over one place and come down at the one after it. */
    private boolean hopped(double x, double y, double z) {
        if (along(x, y, z)) return true;
        double here = graph.distance(anchor, x, y, z);
        for (int s = 0; s < WalkGraph.DEGREE; s++) {
            int over = graph.link(anchor, s);
            if (over < 0) return false;
            if (graph.distance(over, x, y, z) < here && along(over, here, x, y, z)) return true;
        }
        return false;
    }

    private void pass(int node, double x, double y, double z) {
        graph.touch(node);
        anchor = node;
        startX = x;
        startY = y;
        startZ = z;
    }

    private void settle(boolean oneWay) {
        while (anchor >= 0 && count > 0) {
            int end = count - 1, bend = bend(end);
            if (bend < 0) {
                double dx = xs[end] - startX, dy = ys[end] - startY, dz = zs[end] - startZ;
                if (square(dx, dz) + dy * dy < SPACING * SPACING) return;
                bend = end;
            } else {
                // The way to the bend may bend too.
                for (int before; (before = bend(bend)) >= 0;) bend = before;
            }
            place(bend, oneWay);
        }
    }

    /** The position furthest from the straight line to this one, or -1 when all are close to it. */
    private int bend(int end) {
        double dx = xs[end] - startX, dy = ys[end] - startY, dz = zs[end] - startZ;
        double flat = square(dx, dz), most = 1;
        int found = -1;
        for (int i = 0; i < end; i++) {
            double px = xs[i] - startX, pz = zs[i] - startZ;
            double t = flat == 0 ? 0 : Math.clamp((px * dx + pz * dz) / flat, 0, 1);
            double off = Math.max(Math.sqrt(square(px - t * dx, pz - t * dz)) / BEND,
                    Math.abs(ys[i] - startY - t * dy) / SLOPE);
            if (off > most) {
                most = off;
                found = i;
            }
        }
        return found;
    }

    /** Makes the noted position a place, or joins one that is there, and connects it to the last. */
    private void place(int index, boolean oneWay) {
        double x = xs[index], y = ys[index], z = zs[index];
        makeRoom();
        if (anchor < 0) {
            count = 0;
            return;
        }
        int next = join(x, y, z);
        boolean known = next >= 0 && next != anchor;
        if (!known) next = graph.add(x, y, z);
        // Both ends may lie beside the walked line. If the direct one is not free, go through where the player stood.
        double aside = graph.distance(anchor, startX, startY, startZ);
        if (!graph.linked(anchor, next) && (aside > BEND || known && graph.distance(next, x, y, z) > BEND)
                && !free(anchor, next)) {
            if (aside > BEND) anchor = bridge(startX, startY, startZ, oneWay);
            if (known && graph.distance(next, x, y, z) > BEND) anchor = bridge(x, y, z, oneWay);
        }
        connect(anchor, next, oneWay);
        pass(next, x, y, z);
        count -= index + 1;
        System.arraycopy(xs, index + 1, xs, 0, count);
        System.arraycopy(ys, index + 1, ys, 0, count);
        System.arraycopy(zs, index + 1, zs, 0, count);
    }

    private int bridge(double x, double y, double z, boolean oneWay) {
        int node = graph.add(x, y, z);
        connect(anchor, node, oneWay);
        return node;
    }

    private void connect(int from, int to, boolean oneWay) {
        graph.connect(from, to);
        if (!oneWay) graph.connect(to, from);
    }

    private boolean free(int a, int b) {
        return footing.walkable(graph.x(a), graph.y(a), graph.z(a), graph.x(b), graph.y(b), graph.z(b));
    }

    private int join(double x, double y, double z) {
        int same = graph.near(x, y, z, SAME, 0.6, -1);
        if (same >= 0) return same;
        int beside = graph.near(x, y, z, BESIDE, 1, anchor);
        return beside >= 0 && footing.walkable(x, y, z, graph.x(beside), graph.y(beside), graph.z(beside)) ? beside : -1;
    }

    /** One call to place adds at most three. */
    private void makeRoom() {
        while (graph.size() + 3 > graph.limit()) anchor = graph.trim(anchor);
    }

    private static double square(double dx, double dz) { return dx * dx + dz * dz; }
}
