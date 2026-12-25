package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import java.util.Arrays;

/**
 * The shortest way over a {@link WalkGraph}, and the {@link MappedGround} around it when there is one, to wherever
 * comes nearest to a target. Walked places are numbered first, mapped ones after them. Reuses its arrays.
 */
final class WalkSearch {
    /** Learned this close to the target, the way counts as leading there. */
    static final double THERE = 4;
    /** Places this much further from the target than the nearest one compete on the length of the way. */
    private static final double BAND = 2;
    /** An incomplete way must save this much and leave at most this share of the straight distance. */
    private static final double SAVES = 16, LEFT = 0.6, DETOUR = 5;
    /** How far from the player mapped ground may begin, and up to where they count as standing on it. */
    private static final double APPROACH = 16, HEIGHT = 4, ON = 1.5;
    /** Unknown ground up to the way counts double, and much more when a wall is in between. */
    private static final double UNKNOWN = 2, WALLED = 24;
    /** Closer together than this, two points are one. */
    private static final double SAME = 0.75;

    private double[] cost = new double[0];
    private int[] from = new int[0], via = new int[0], heap = new int[0], slot = new int[0];
    private int queued;
    /** For tests: visits everything, also past the target. */
    boolean whole;
    private final MappedWays.Near near = new MappedWays.Near(), goal = new MappedWays.Near();
    private final double[] price = new double[4];
    /** Whether the mapped step beside the target may be walked from its beginning, or from its end, up to there. */
    private final boolean[] forth = new boolean[4], back = new boolean[4];
    /** Places to keep out of, or null. Never looked at per step of an ordinary search: that has its own loop. */
    private WalkAvoid avoid;

    /**
     * @param own the walked place to begin at, or -1
     * @param joined whether the player stands on it
     * @param mapped null for walked ground alone
     * @param y the target's height, or NaN when it has none
     * @return null when no known way helps
     */
    WalkWay find(WalkGraph graph, int own, boolean joined, MappedGround mapped, Footing footing, Vec3 feet,
            double x, double y, double z) {
        return find(graph, own, joined, mapped, footing, feet, x, y, z, null);
    }

    /** @param avoid places that no part of the way may pass through, or null */
    WalkWay find(WalkGraph graph, int own, boolean joined, MappedGround mapped, Footing footing, Vec3 feet,
            double x, double y, double z, WalkAvoid avoid) {
        int walked = graph.size(), size = clear(graph, mapped);
        this.avoid = avoid;
        if (avoid != null) {
            avoid.stand(feet);
            if (own >= 0 && !avoid.open(feet, at(graph, own))) own = -1;
        }
        double ownGap = own < 0 || joined ? 0 : graph.distance(own, feet.x(), feet.y(), feet.z());
        begin(graph, own, ownGap, mapped, footing, feet);
        // The target may lie beside a long mapped step, far from both its ends.
        goal.count = 0;
        if (mapped != null) mapped.ways.near(x, y, z, THERE, THERE, goal);
        if (avoid != null) keepEnds(mapped, x, y, z);
        sides(mapped);
        double nearest = avoid != null ? spreadAround(graph, mapped, walked, size, x, y, z)
                : spread(graph, mapped, walked, x, y, z, whole ? Double.NEGATIVE_INFINITY : closest(graph, mapped, size, x, y, z));

        for (int i = 0; i < goal.count; i++) {
            if (arrival(mapped, i, walked) < Double.POSITIVE_INFINITY) nearest = Math.min(nearest, left(mapped, i, y));
        }
        int end = -1, onto = -1;
        double best = Double.POSITIVE_INFINITY, there = nearest + BAND;
        // The player's own ground may end a little earlier than mapped ground.
        double ownThere = mapped == null || nearest > THERE ? there : Math.max(there, THERE);
        for (int n = 0; n < size; n++) {
            if (cost[n] == Double.POSITIVE_INFINITY) continue;
            double left = distance(graph, mapped, walked, n, x, y, z);
            if (left <= (n < walked ? ownThere : there) && cost[n] + left < best
                    && (avoid == null || ends(graph, mapped, walked, n, x, y, z))) {
                best = cost[n] + left;
                end = n;
            }
        }
        for (int i = 0; i < goal.count; i++) {
            double left = left(mapped, i, y), total = arrival(mapped, i, walked) + left;
            if (left <= there && total < best) {
                best = total;
                onto = i;
            }
        }
        if (end < 0 && onto < 0) return null;
        return build(graph, mapped, walked, feet, own, ownGap, end, onto, x, y, z);
    }

    /** Whether the last stretch, which nobody knows, keeps out too. */
    private boolean ends(double px, double py, double pz, double x, double y, double z) {
        return avoid.open(px, py, pz, x, Double.isNaN(y) ? py + 1 : y, z);
    }

    private boolean ends(WalkGraph graph, MappedGround mapped, int walked, int node, double x, double y, double z) {
        if (node < walked) return ends(graph.x(node), graph.y(node), graph.z(node), x, y, z);
        int place = node - walked;
        return ends(mapped.ways.x(place), mapped.ways.y(place), mapped.ways.z(place), x, y, z);
    }

    /** Leaves out the steps beside the target from which the last stretch would lead through a place to avoid. */
    private void keepEnds(MappedGround mapped, double x, double y, double z) {
        int kept = 0;
        for (int i = 0; i < goal.count; i++) {
            int step = goal.step[i];
            double t = goal.along[i];
            if (!ends(mapped.ways.x(step, t), mapped.ways.y(step, t), mapped.ways.z(step, t), x, y, z)) continue;
            goal.step[kept] = step;
            goal.along[kept] = t;
            goal.beside[kept++] = goal.beside[i];
        }
        goal.count = kept;
    }

    private void sides(MappedGround mapped) {
        for (int i = 0; i < goal.count; i++) {
            int step = goal.step[i];
            double t = goal.along[i];
            forth[i] = mapped.open(step) && (avoid == null || open(mapped.ways, step, 0, t));
            back[i] = mapped.open(mapped.ways.twin(step)) && (avoid == null || open(mapped.ways, step, 1, t));
        }
    }

    /** Part of a mapped step, from one point along it to another. */
    private boolean open(MappedWays ways, int step, double from, double to) {
        return avoid.open(ways.x(step, from), ways.y(step, from), ways.z(step, from), ways.x(step, to), ways.y(step, to), ways.z(step, to));
    }

    /** As {@link #spread}, but it tries every step against the places to avoid and visits all that is left. */
    private double spreadAround(WalkGraph graph, MappedGround mapped, int walked, int size, double x, double y, double z) {
        while (queued > 0) {
            int node = pop();
            double here = cost[node];
            if (node < walked) {
                double px = graph.x(node), py = graph.y(node), pz = graph.z(node);
                for (int s = 0; s < WalkGraph.DEGREE; s++) {
                    int next = graph.link(node, s);
                    if (next < 0) break;
                    double total = here + graph.distance(node, next);
                    if (total < cost[next] && avoid.open(px, py, pz, graph.x(next), graph.y(next), graph.z(next))) reach(next, total, node, 0);
                }
                if (mapped == null) continue;
                var ways = mapped.ways;
                for (int j = mapped.firstOfOwn(node); j >= 0; j = mapped.nextOfOwn(j)) {
                    int far = mapped.far(j), next = walked + far;
                    double total = here + mapped.cost(j);
                    if (mapped.leadsOut(j) && total < cost[next] && avoid.open(px, py, pz, ways.x(far), ways.y(far), ways.z(far))) {
                        reach(next, total, node, j);
                    }
                }
                continue;
            }
            int place = node - walked;
            var ways = mapped.ways;
            double px = ways.x(place), py = ways.y(place), pz = ways.z(place);
            for (int step = ways.first(place), last = ways.first(place + 1); step < last; step++) {
                int to = ways.to(step), next = walked + to;
                double total = here + ways.cost(step) * MappedGround.WEIGHT;
                if (mapped.open(step) && total < cost[next] && avoid.open(px, py, pz, ways.x(to), ways.y(to), ways.z(to))) {
                    reach(next, total, node, step);
                }
            }
            for (int j = mapped.firstOfMapped(place); j >= 0; j = mapped.nextOfMapped(j)) {
                int next = mapped.own(j);
                double total = here + mapped.cost(j);
                if (mapped.leadsIn(j) && total < cost[next] && avoid.open(px, py, pz, graph.x(next), graph.y(next), graph.z(next))) {
                    reach(next, total, node, j);
                }
            }
        }
        double nearest = Double.POSITIVE_INFINITY;
        for (int n = 0; n < size; n++) {
            if (cost[n] == Double.POSITIVE_INFINITY) continue;
            double left = distance(graph, mapped, walked, n, x, y, z);
            if (left < nearest && ends(graph, mapped, walked, n, x, y, z)) nearest = left;
        }
        return nearest;
    }

    /** Known ground nearest to the target, whether a way leads there or not. */
    private double closest(WalkGraph graph, MappedGround mapped, int size, double x, double y, double z) {
        double closest = Double.POSITIVE_INFINITY;
        for (int n = 0; n < size; n++) closest = Math.min(closest, distance(graph, mapped, graph.size(), n, x, y, z));
        for (int i = 0; i < goal.count; i++) {
            if (mapped.open(goal.step[i]) || mapped.open(mapped.ways.twin(goal.step[i]))) closest = Math.min(closest, left(mapped, i, y));
        }
        return closest;
    }

    /** Makes room and forgets the last search. Returns how many places there are. */
    private int clear(WalkGraph graph, MappedGround mapped) {
        int size = graph.size() + (mapped == null ? 0 : mapped.ways.size());
        if (cost.length < size) {
            int room = size + 256;
            cost = new double[room];
            from = new int[room];
            via = new int[room];
            heap = new int[room];
            slot = new int[room];
        }
        Arrays.fill(cost, 0, size, Double.POSITIVE_INFINITY);
        Arrays.fill(slot, 0, size, -1);
        queued = 0;
        near.count = 0;
        avoid = null;
        return size;
    }

    private void begin(WalkGraph graph, int own, double ownGap, MappedGround mapped, Footing footing, Vec3 feet) {
        if (own >= 0) reach(own, ownGap * UNKNOWN, -1, 0);
        if (mapped != null) {
            mapped.join(graph);
            begin(mapped, footing, feet, graph.size());
        }
    }

    /** What it costs to walk from the player to each of these. Infinite where no known way leads. */
    double[] reach(WalkGraph graph, int own, boolean joined, MappedGround mapped, Footing footing, Vec3 feet, WalkSpot[] spots) {
        clear(graph, mapped);
        begin(graph, own, own < 0 || joined ? 0 : graph.distance(own, feet.x(), feet.y(), feet.z()), mapped, footing, feet);
        return spread(graph, mapped, spots);
    }

    /** What it costs to walk from one of these to each of the others. */
    double[] reach(WalkGraph graph, MappedGround mapped, WalkSpot begin, WalkSpot[] spots) {
        clear(graph, mapped);
        int walked = graph.size();
        for (int i = 0; i < begin.own.length; i++) {
            if (begin.ownLeft[i] <= begin.nearest + BAND) reach(begin.own[i], begin.ownLeft[i], -1, 0);
        }
        for (int i = 0; i < begin.mapped.length; i++) {
            if (begin.mappedLeft[i] <= begin.nearest + BAND) reach(walked + begin.mapped[i], begin.mappedLeft[i], -1, 0);
        }
        for (int i = 0; i < begin.steps.count; i++) {
            if (begin.stepLeft[i] > begin.nearest + BAND) continue;
            int seed = near.count++;
            near.step[seed] = begin.steps.step[i];
            near.along[seed] = begin.steps.along[i];
            price[seed] = begin.stepLeft[i];
            enter(mapped, seed, walked);
        }
        return spread(graph, mapped, spots);
    }

    private double[] spread(WalkGraph graph, MappedGround mapped, WalkSpot[] spots) {
        spread(graph, mapped, graph.size(), 0, Double.NaN, 0, Double.NEGATIVE_INFINITY);
        double[] costs = new double[spots.length];
        for (int i = 0; i < costs.length; i++) costs[i] = cost(spots[i], mapped, graph.size());
        return costs;
    }

    /** As a way to one place ends: where it comes nearest, or a little further when that is shorter. */
    private double cost(WalkSpot spot, MappedGround mapped, int walked) {
        double none = Double.POSITIVE_INFINITY, nearest = none, best = none;
        for (int i = 0; i < spot.own.length; i++) if (cost[spot.own[i]] < none) nearest = Math.min(nearest, spot.ownLeft[i]);
        for (int i = 0; i < spot.mapped.length; i++) {
            if (cost[walked + spot.mapped[i]] < none) nearest = Math.min(nearest, spot.mappedLeft[i]);
        }
        goal.count = spot.steps.count;
        for (int i = 0; i < goal.count; i++) {
            goal.step[i] = spot.steps.step[i];
            goal.along[i] = spot.steps.along[i];
        }
        sides(mapped);
        for (int i = 0; i < goal.count; i++) {
            if (arrival(mapped, i, walked) < none) nearest = Math.min(nearest, spot.stepLeft[i]);
        }
        double there = nearest + BAND, ownThere = mapped == null || nearest > THERE ? there : Math.max(there, THERE);
        for (int i = 0; i < spot.own.length; i++) {
            if (spot.ownLeft[i] <= ownThere) best = Math.min(best, cost[spot.own[i]] + spot.ownLeft[i]);
        }
        for (int i = 0; i < spot.mapped.length; i++) {
            if (spot.mappedLeft[i] <= there) best = Math.min(best, cost[walked + spot.mapped[i]] + spot.mappedLeft[i]);
        }
        for (int i = 0; i < goal.count; i++) {
            if (spot.stepLeft[i] <= there) best = Math.min(best, arrival(mapped, i, walked) + spot.stepLeft[i]);
        }
        return best;
    }

    /** Mapped ground around the player. */
    private void begin(MappedGround mapped, Footing footing, Vec3 feet, int walked) {
        var ways = mapped.ways;
        ways.near(feet.x(), feet.y(), feet.z(), APPROACH, HEIGHT, near);
        for (int i = 0; i < near.count; i++) {
            int step = near.step[i], twin = ways.twin(step);
            double t = near.along[i], beside = near.beside[i];
            price[i] = Double.POSITIVE_INFINITY;
            if (!mapped.open(step) && !mapped.open(twin)) continue;
            if (avoid != null && !avoid.open(feet, on(ways, step, t))) continue;
            price[i] = beside * UNKNOWN;
            if (beside > ON && footing.blocked(feet.x(), feet.y(), feet.z(), ways.x(step, t), ways.y(step, t), ways.z(step, t))) {
                price[i] += WALLED;
            }
            enter(mapped, i, walked);
        }
    }

    /** From beside a mapped step to its ends. */
    private void enter(MappedGround mapped, int seed, int walked) {
        var ways = mapped.ways;
        int step = near.step[seed], twin = ways.twin(step);
        double length = ways.cost(step) * MappedGround.WEIGHT, t = near.along[seed];
        if (mapped.open(step) && (avoid == null || open(ways, step, t, 1))) reach(walked + ways.to(step), price[seed] + length * (1 - t), -1, seed);
        if (mapped.open(twin) && (avoid == null || open(ways, step, t, 0))) reach(walked + ways.from(step), price[seed] + length * t, -1, seed);
    }

    /**
     * Visits what can be reached. Returns the shortest distance left to the target, but for the steps beside it.
     *
     * @param closest the least there can be left. Once the way comes that near, it ends where nothing further on can be
     *     shorter, with the same answer. Negative to visit everything
     */
    private double spread(WalkGraph graph, MappedGround mapped, int walked, double x, double y, double z, double closest) {
        double nearest = Double.POSITIVE_INFINITY, best = Double.POSITIVE_INFINITY;
        boolean there = false, first = true;
        while (queued > 0) {
            int node = pop();
            double here = cost[node], left = distance(graph, mapped, walked, node, x, y, z);
            nearest = Math.min(nearest, left);
            if (closest >= 0) {
                if (left <= closest + BAND) {
                    best = Math.min(best, here + left);
                    there |= left <= closest;
                }
                // A step beside the target counts from when one of its ends was reached, or at once beside the player.
                for (int i = 0; i < goal.count; i++) {
                    int step = goal.step[i], end = node - walked;
                    if (!first && end != mapped.ways.from(step) && end != mapped.ways.to(step)) continue;
                    double rest = left(mapped, i, y);
                    if (rest > closest + BAND) continue;
                    double total = arrival(mapped, i, walked) + rest;
                    best = Math.min(best, total);
                    there |= rest <= closest && total < Double.POSITIVE_INFINITY;
                }
                first = false;
                if (there && here > best) break;
            }
            if (node < walked) {
                for (int s = 0; s < WalkGraph.DEGREE; s++) {
                    int next = graph.link(node, s);
                    if (next < 0) break;
                    reach(next, here + graph.distance(node, next), node, 0);
                }
                if (mapped == null) continue;
                for (int j = mapped.firstOfOwn(node); j >= 0; j = mapped.nextOfOwn(j)) {
                    if (mapped.leadsOut(j)) reach(walked + mapped.far(j), here + mapped.cost(j), node, j);
                }
                continue;
            }
            int place = node - walked;
            var ways = mapped.ways;
            for (int step = ways.first(place), last = ways.first(place + 1); step < last; step++) {
                if (mapped.open(step)) reach(walked + ways.to(step), here + ways.cost(step) * MappedGround.WEIGHT, node, step);
            }
            for (int j = mapped.firstOfMapped(place); j >= 0; j = mapped.nextOfMapped(j)) {
                if (mapped.leadsIn(j)) reach(mapped.own(j), here + mapped.cost(j), node, j);
            }
        }
        return nearest;
    }

    private void reach(int node, double total, int before, int how) {
        if (total >= cost[node]) return;
        cost[node] = total;
        from[node] = before;
        via[node] = how;
        push(node);
    }

    private static double distance(WalkGraph graph, MappedGround mapped, int walked, int node, double x, double y, double z) {
        return node < walked ? graph.distance(node, x, y, z) : mapped.ways.distance(node - walked, x, y, z);
    }

    private double left(MappedGround mapped, int i, double y) {
        double up = Double.isNaN(y) ? 0 : mapped.ways.y(goal.step[i], goal.along[i]) - y;
        return Math.sqrt(goal.beside[i] * goal.beside[i] + up * up);
    }

    /** What the way costs up to the point of a mapped step beside the target. */
    private double arrival(MappedGround mapped, int i, int walked) {
        var ways = mapped.ways;
        int step = goal.step[i];
        double length = ways.cost(step) * MappedGround.WEIGHT, t = goal.along[i];
        double total = Double.POSITIVE_INFINITY;
        if (forth[i]) total = cost[walked + ways.from(step)] + length * t;
        if (back[i]) total = Math.min(total, cost[walked + ways.to(step)] + length * (1 - t));
        int same = beginning(mapped, i);
        return same < 0 ? total : Math.min(total, price[same] + length * Math.abs(t - near.along[same]));
    }

    /** The player and the target stand beside the same step: where it was entered, if it leads from one to the other. */
    private int beginning(MappedGround mapped, int i) {
        for (int n = 0; n < near.count; n++) {
            if (near.step[n] == goal.step[i] && price[n] < Double.POSITIVE_INFINITY
                    && mapped.open(goal.along[i] >= near.along[n] ? near.step[n] : mapped.ways.twin(near.step[n]))
                    && (avoid == null || open(mapped.ways, near.step[n], near.along[n], goal.along[i]))) return n;
        }
        return -1;
    }

    private WalkWay build(WalkGraph graph, MappedGround mapped, int walked, Vec3 feet, int own, double ownGap,
            int end, int onto, double x, double y, double z) {
        boolean direct = false;
        int step = -1;
        if (onto >= 0) {
            step = goal.step[onto];
            var ways = mapped.ways;
            double length = ways.cost(step) * MappedGround.WEIGHT, t = goal.along[onto], total = arrival(mapped, onto, walked);
            int same = beginning(mapped, onto);
            direct = same >= 0 && price[same] + length * Math.abs(t - near.along[same]) <= total;
            boolean forth = this.forth[onto] && cost[walked + ways.from(step)] + length * t <= total;
            if (!forth) step = ways.twin(step);
            end = direct ? -1 : walked + (forth ? ways.from(goal.step[onto]) : ways.to(goal.step[onto]));
            if (direct) step = t >= near.along[same] ? goal.step[onto] : ways.twin(goal.step[onto]);
        }
        int count = 0, first = -1;
        for (int n = end; n >= 0; n = from[n]) {
            heap[count++] = n;
            first = n;
        }
        boolean fromOwn = first == own && own >= 0 && !direct;
        int seed = fromOwn ? -1 : direct ? beginning(mapped, onto) : via[first];
        double gap = fromOwn ? ownGap : near.beside[seed];
        if (fromOwn && end == own && onto < 0) return null;
        double left = onto >= 0 ? left(mapped, onto, y) : distance(graph, mapped, walked, end, x, y, z);
        double total = onto >= 0 ? arrival(mapped, onto, walked) : cost[end];
        double straight = fromOwn ? graph.distance(own, x, y, z) : distance(feet, x, y, z), saved = straight - left;
        if (left > THERE && (saved < SAVES || left > straight * LEFT || total > DETOUR * saved)) return null;
        // Mapped ground is everywhere: it has to be worth going to.
        if (!fromOwn && (saved <= 1 || gap > ON && gap * 2 > straight)) return null;

        var way = new WalkWay(gap);
        int part = -1;
        if (fromOwn) way.add(at(graph, own), Ground.WALKED, WalkWay.START, -1, -1);
        else {
            int entered = near.step[seed];
            double t = near.along[seed];
            way.add(new Vec3(mapped.ways.x(entered, t), mapped.ways.y(entered, t), mapped.ways.z(entered, t)),
                    Ground.MAPPED, WalkWay.START, -1, -1);
            part = mapped.ways.part(mapped.ways.from(entered));
            if (!direct) {
                int out = mapped.ways.to(entered) == first - walked ? entered : mapped.ways.twin(entered);
                append(way, at(mapped.ways, first - walked), WalkWay.STEP, out);
            }
        }
        for (int i = count - 2; i >= 0; i--) {
            int node = heap[i], before = from[node], how = via[node];
            if (node < walked) {
                if (before < walked) way.add(at(graph, node), Ground.WALKED, WalkWay.OWN, before, node);
                else append(way, at(graph, node), WalkWay.JOIN, how);
                continue;
            }
            Vec3 to = at(mapped.ways, node - walked);
            part = mapped.ways.part(node - walked);
            if (before < walked) append(way, to, WalkWay.JOIN, how);
            else if (mapped.ways.leap(how)) way.add(to, Ground.LEAP, WalkWay.STEP, how, -1);
            else append(way, to, WalkWay.STEP, how);
        }
        if (onto >= 0) {
            double t = goal.along[onto];
            int on = goal.step[onto];
            append(way, new Vec3(mapped.ways.x(on, t), mapped.ways.y(on, t), mapped.ways.z(on, t)), WalkWay.STEP, step);
        }
        if (way.size() == 1) return null;
        return left > THERE && part >= 0 && elsewhere(mapped, part) ? null : way;
    }

    /** The target stands on mapped ground that does not hang together with this: the way would end at a wrong place. */
    private boolean elsewhere(MappedGround mapped, int part) {
        for (int i = 0; i < goal.count; i++) {
            if (mapped.ways.part(mapped.ways.from(goal.step[i])) == part) return false;
        }
        return goal.count > 0;
    }

    /** Around places to avoid every bend counts: leaving one out would draw a line nobody tried. */
    private void append(WalkWay way, Vec3 to, byte kind, int ref) {
        if (way.points.getLast().distanceTo(to) >= (avoid == null ? SAME : 0.01)) way.mapped(to, kind, ref);
    }

    private static Vec3 at(WalkGraph graph, int node) { return new Vec3(graph.x(node), graph.y(node), graph.z(node)); }
    private static Vec3 on(MappedWays ways, int step, double t) { return new Vec3(ways.x(step, t), ways.y(step, t), ways.z(step, t)); }
    private static Vec3 at(MappedWays ways, int place) { return new Vec3(ways.x(place), ways.y(place), ways.z(place)); }

    private static double distance(Vec3 feet, double x, double y, double z) {
        double dx = feet.x() - x, dy = Double.isNaN(y) ? 0 : feet.y() - y, dz = feet.z() - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private void push(int node) {
        int at = slot[node];
        if (at < 0) at = queued++;
        while (at > 0) {
            int parent = (at - 1) / 2;
            if (cost[heap[parent]] <= cost[node]) break;
            put(at, heap[parent]);
            at = parent;
        }
        put(at, node);
    }

    private int pop() {
        int top = heap[0], last = heap[--queued];
        int at = 0;
        while (2 * at + 1 < queued) {
            int child = 2 * at + 1;
            if (child + 1 < queued && cost[heap[child + 1]] < cost[heap[child]]) child++;
            if (cost[heap[child]] >= cost[last]) break;
            put(at, heap[child]);
            at = child;
        }
        if (queued > 0) put(at, last);
        return top;
    }

    private void put(int at, int node) {
        heap[at] = node;
        slot[node] = at;
    }
}
