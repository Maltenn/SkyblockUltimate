package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Picks the next secret of the room the player is in, and the way to it: one the player walked before, or one worked out
 * from the blocks of this room. The work is spread over ticks; until it is done there is only the direction.
 */
final class RoomWays {
    /** Places looked at per tick: some 25,000 blocks read, a fifth of a millisecond. */
    static final int BUDGET = 2000;
    /** Calls between two readings of a room whose blocks change, and between two looks for a way that is lost. */
    private static final int REST = 10;
    /** A detour a player takes gladly over leaving the usual way. */
    private static final double HABIT = 4;

    /** The ground at one moment, with the ways found on it. */
    private static final class Sheet {
        final RoomWalk walk;
        final int version, rules;
        final Map<RoomGoal, Reach> goals = new HashMap<>();
        /** Everywhere the player can get to, for goals no way leads to. */
        RoomWalk.Flood around;
        /** The player's own ways that a wall stands on now. */
        final Map<Walked, Boolean> walled = new IdentityHashMap<>();

        Sheet(RoomWalk walk, int version, int rules) {
            this.rules = rules;
            this.walk = walk;
            this.version = version;
        }

        Reach reach(RoomGoal goal) { return goals.computeIfAbsent(goal, g -> new Reach(walk, g)); }
    }

    private static final class Reach {
        /** Where the secret is taken from most easily, -1 when nobody can stand there. */
        final int stand;
        final RoomWalk.Flood ways;
        /** To the closest place there is. */
        RoomWalk.Flood near;

        Reach(RoomWalk walk, RoomGoal goal) {
            var seeds = walk.beside(goal.kind(), goal.block());
            int best = -1, least = Integer.MAX_VALUE;
            for (int[] seed : seeds) {
                if (seed[1] >= least) continue;
                least = seed[1];
                best = seed[0];
            }
            stand = best;
            ways = walk.new Flood(false, seeds);
        }
    }

    /** One of the player's own ways in the world, worked out once per room. */
    private record Walked(RoomRoute.Step to, List<Vec3> points, List<String> kinds) {}

    private final GroundBlocks blocks;
    private GroundBlocks.Ground ground = GroundBlocks.Ground.NONE;
    private RoomInfo room;
    private Vec3 min, max;
    private boolean[] columns;
    private Sheet sheet, next, laid;
    private List<RoomGoal> goals = List.of();
    private List<RoomRoute> known = List.of();
    private List<Walked> walked = List.of();
    private RoomWay way;
    private int calls, begun, lost;
    private boolean stale, settled;
    private Vec3 feet, chosen;
    /** A Dungeonbreaker is at hand, and what it did not take. Another number after either changed. */
    private boolean breaker;
    private final Set<Vec3> barred = new HashSet<>();
    private int rules;

    RoomWays(GroundBlocks blocks) { this.blocks = blocks; }

    void leave() {
        ground.close();
        ground = GroundBlocks.Ground.NONE;
        room = null;
        sheet = next = laid = null;
        goals = List.of();
        known = List.of();
        walked = List.of();
        way = null;
        settled = false;
        feet = null;
        barred.clear();
    }

    /** Whether walls may be broken. The game allows it in every room but a puzzle. */
    void breaker(boolean now) {
        if (breaker == now) return;
        breaker = now;
        rules++;
    }

    /** The game said that this block cannot be broken, so no way of this visit leads through it. */
    void barred(Vec3 block) {
        if (barred.add(block)) rules++;
    }

    /** Whether something fills this block now. */
    boolean stands(Vec3 block) { return ground.at((int) block.x(), (int) block.y(), (int) block.z()) > 0; }

    /** Whether the ground read last is still the ground, with the same walls that may be broken. */
    private boolean current(Sheet of) { return of != null && of.version == ground.version() && of.rules == rules; }

    /** @param known the ways kept for this room */
    void enter(RoomInfo now, Vec3 feet, List<RoomGoal> goals, List<RoomRoute> known) {
        if (room == null || !room.cells().equals(now.cells()) || !now.frame().equals(room.frame()) || feet.y() < min.y()) {
            leave();
            room = now;
            box(feet, goals);
            ground = blocks.read(min, max);
            begun = calls - REST;
        }
        if (goals.equals(this.goals) && known.equals(this.known)) return;
        this.goals = List.copyOf(goals);
        if (!known.equals(this.known)) {
            walked = new ArrayList<>();
            for (var leg : known) {
                if (leg.between().isEmpty()) continue;
                walked.add(new Walked(leg.to(), leg.between().stream().map(s -> room.frame().toWorld(s.position()).add(.5, 0, .5)).toList(),
                        leg.between().stream().map(RoomRoute.Step::kind).toList()));
            }
        }
        this.known = known;
        stale = true;
    }

    private void box(Vec3 feet, List<RoomGoal> goals) {
        var corners = RoomFrame.corners(room.cells(), room.frame().top());
        double low = Math.min(56, feet.y());
        for (var goal : goals) low = Math.min(low, goal.block().y());
        min = new Vec3(corners.getFirst().x(), Math.floor(low) - 4, corners.getFirst().z());
        max = new Vec3(corners.get(2).x(), room.frame().top() - 1, corners.get(2).z());
        columns = RoomWalk.columns(min, max, room.cells());
    }

    /** Once per tick. Costs nothing once every way is known, until a block changes. */
    void think() {
        if (room == null || goals.isEmpty() || feet == null || settled && current(sheet)) return;
        settled = work(feet);
    }

    /** The way to the next secret from here, null when none is open. The same object comes back until it changes. */
    RoomWay lead(Vec3 feet) {
        calls++;
        if (room == null || goals.isEmpty()) return null;
        boolean still = feet.equals(this.feet);
        this.feet = feet;
        if (still && !stale) return way;
        // The place closest to a goal nobody can reach depends on where the player is.
        if (way != null && !way.arrives()) settled = false;
        // A mere direction has no way to leave: it is looked at again every few blocks, so that it turns to what is near.
        boolean off = way != null && calls - lost >= REST / 2 && (way.points().isEmpty() ? feet.distanceTo(chosen) > 4
                : way.nearest(feet, 0, way.points().size()).off() > (way.walked() ? RoomWay.ON + 1 : 2.5));
        if (!stale && !off) return way;
        if (off) lost = calls;
        stale = settled = false;
        var goal = choose(feet);
        var found = goal == null ? null : to(goal, feet);
        // Worked out on the same ground for the same secret, and the player is on it: the corners stay where they are.
        boolean same = found != null && way != null && !off && laid == sheet && found.goal().equals(way.goal())
                && found.arrives() && way.arrives() && !found.walked() && !way.walked()
                && way.nearest(feet, 0, way.points().size()).off() <= 1;
        if (!same) way = found;
        laid = sheet;
        chosen = feet;
        return way;
    }

    /** @return whether nothing is left to do */
    private boolean work(Vec3 feet) {
        if (next == null && ground.ready() && !current(sheet) && calls - begun >= REST) {
            begun = calls;
            next = new Sheet(new RoomWalk(ground, min, max, columns, breaker && !room.type().equals("puzzle")
                    ? (x, y, z) -> !barred.contains(new Vec3(x, y, z)) : null), ground.version(), rules);
        }
        int budget = BUDGET;
        if (next != null) {
            budget = next.walk.build(budget);
            if (!next.walk.built()) return false;
            // The old ways stay until the way to the goal that is shown is there again.
            budget = search(next, feet, budget, true);
            if (budget <= 0) return false;
            sheet = next;
            next = null;
            stale = true;
        }
        return sheet != null && search(sheet, feet, budget, false) == BUDGET;
    }

    /** The goal that is shown goes first. Nothing left of the budget means there is more to do. */
    private int search(Sheet on, Vec3 feet, int budget, boolean one) {
        if (way != null && goals.contains(way.goal())) {
            budget = search(on, way.goal(), feet, budget);
            if (one) return budget;
        }
        for (var goal : goals) {
            if (budget <= 0) break;
            if (goal.lever() && (way == null || !goal.equals(way.goal()))) continue;
            budget = search(on, goal, feet, budget);
            if (one) break;
        }
        return budget;
    }

    private int search(Sheet on, RoomGoal goal, Vec3 feet, int budget) {
        if (budget <= 0) return budget;
        var reach = on.goals.get(goal);
        if (reach == null) {
            reach = on.reach(goal);
            budget -= 200;
        }
        if (!reach.ways.done()) {
            budget = reach.ways.run(budget);
            if (!reach.ways.done()) return 0;
            stale |= on == sheet;
        }
        if (way == null || !goal.equals(way.goal())) return budget;
        // No way there: as near as the ground goes.
        int here = on.walk.under(feet);
        if (here < 0 || reach.ways.reached(here) || learned(goal, feet, true) != null
                || reach.near != null && reach.near.done() && (reach.near.reached(here) || calls - lost < REST)) return budget;
        if (reach.near == null || reach.near.done()) {
            if (on.around == null || on.around.done() && !on.around.reached(here)) on.around = on.walk.new Flood(true, List.of(new int[] {here, 0}));
            budget = on.around.run(budget);
            if (!on.around.done()) return 0;
            reach.near = on.walk.new Flood(false, List.of(new int[] {on.around.closest(goal.block()), 0}));
        }
        budget = reach.near.run(budget);
        if (!reach.near.done()) return 0;
        lost = calls;
        stale |= on == sheet;
        return budget;
    }

    private double walk(RoomGoal goal, int node) {
        var reach = sheet == null ? null : sheet.goals.get(goal);
        return reach == null || !reach.ways.done() ? Double.NaN : reach.ways.cost(node);
    }

    /** Through walls it is a guess, and a secret that cannot be reached now can wait. */
    private static double guess(double walk, double straight) {
        return Double.isNaN(walk) ? straight * 1.5 : Double.isInfinite(walk) ? straight * 1.5 + 60 : walk;
    }

    private RoomGoal choose(Vec3 feet) {
        var open = goals.stream().filter(g -> !g.lever()).toList();
        if (open.isEmpty()) return null;
        int here = sheet == null ? -1 : sheet.walk.under(feet);
        var start = new double[open.size()];
        for (int i = 0; i < start.length; i++) {
            start[i] = guess(here < 0 ? Double.NaN : walk(open.get(i), here), feet.distanceTo(open.get(i).block()));
            var usual = learned(open.get(i), feet, true);
            if (usual != null) start[i] = Math.min(start[i], length(usual, feet));
        }
        double[] totals = RouteOrder.totals(start, (i, j) -> between(open.get(i), open.get(j)));
        int first = RouteOrder.first(totals);
        // The goal does not jump around: another one has to be clearly better.
        int now = way == null ? -1 : open.indexOf(way.goal());
        if (now >= 0 && totals[now] <= totals[first] * 1.15 + 6) first = now;
        return lever(open.get(first), feet, here);
    }

    private double between(RoomGoal a, RoomGoal b) {
        var reach = sheet == null ? null : sheet.goals.get(a);
        double cost = guess(reach == null ? Double.NaN : walk(b, reach.stand), a.block().distanceTo(b.block()));
        for (var leg : known) {
            if (leg.from() != null && RoomRoute.same(leg.from(), a.step()) && RoomRoute.same(leg.to(), b.step())) cost = Math.min(cost, leg.cost());
        }
        return cost;
    }

    /** No way there now, but the player's own way there began at a lever that is still up: that one first. */
    private RoomGoal lever(RoomGoal goal, Vec3 feet, int here) {
        if (here < 0 || !Double.isInfinite(walk(goal, here))) return goal;
        RoomGoal pull = null;
        for (var leg : known) {
            if (!RoomRoute.same(leg.to(), goal.step())) continue;
            var from = leg.from();
            var lever = from == null || !from.kind().equals("lever") ? null
                    : goals.stream().filter(g -> g.lever() && RoomRoute.same(g.step(), from)).findFirst().orElse(null);
            // Some other way of theirs needs no lever.
            if (lever == null) return goal;
            pull = lever;
        }
        return pull == null ? goal : pull;
    }

    private RoomWay to(RoomGoal goal, Vec3 feet) {
        var usual = learned(goal, feet, true);
        int here = sheet == null ? -1 : sheet.walk.under(feet);
        var reach = sheet == null ? null : sheet.goals.get(goal);
        double cost = here < 0 ? Double.NaN : walk(goal, here);
        boolean found = !Double.isNaN(cost) && !Double.isInfinite(cost);
        if (usual != null && (!found || length(usual, feet) <= cost * 1.15 + HABIT)) return usual;
        if (found) return onFoot(goal, reach.ways.path(here), true);
        usual = learned(goal, feet, false);
        if (usual != null) return usual;
        if (reach != null && reach.near != null && reach.near.done() && reach.near.reached(here)) {
            var points = reach.near.path(here);
            if (points.points().getLast().distanceTo(goal.block()) < feet.distanceTo(goal.block()) - 3) return onFoot(goal, points, false);
        }
        return RoomWay.straight(goal);
    }

    private static RoomWay onFoot(RoomGoal goal, RoomWalk.Path path, boolean arrives) {
        return new RoomWay(goal, List.copyOf(path.points()), path.digs().stream().map(d -> d.isEmpty() ? RoomRoute.WALK : RoomRoute.DIG).toList(),
                false, arrives, List.copyOf(path.digs()));
    }

    private static double length(RoomWay way, Vec3 feet) {
        var spot = way.nearest(feet, 0, way.points().size());
        return spot.off() + way.left(spot);
    }

    /**
     * Whether a wall stands on a way of old: it was broken then, or a lever had opened it. Only where the way is level and
     * the wall as high as a body, because a saved way cuts corners a little.
     */
    private boolean walled(Walked leg) {
        if (sheet == null) return false;
        return sheet.walled.computeIfAbsent(leg, _ -> {
            for (int i = 1; i < leg.points.size(); i++) {
                Vec3 a = leg.points.get(i - 1), b = leg.points.get(i);
                if (!leg.kinds.get(i).equals(RoomRoute.WALK) || Math.abs(a.y() - b.y()) > .5) continue;
                double length = a.distanceTo(b);
                int inside = 0;
                for (double at = 0; at <= length; at += .25) {
                    double t = length == 0 ? 0 : at / length;
                    int x = (int) Math.floor(a.x() + (b.x() - a.x()) * t), y = (int) Math.floor(a.y() + .01), z = (int) Math.floor(a.z() + (b.z() - a.z()) * t);
                    inside = ground.at(x, y, z) == 16 && ground.at(x, y + 1, z) == 16 ? inside + 1 : 0;
                    if (inside >= 4) return true;
                }
            }
            return false;
        });
    }

    /** The shortest of the player's own ways there. @param near only those that pass by the player */
    private RoomWay learned(RoomGoal goal, Vec3 feet, boolean near) {
        RoomWay best = null;
        double least = Double.MAX_VALUE;
        for (var leg : walked) {
            if (!RoomRoute.same(leg.to, goal.step()) || walled(leg)) continue;
            var one = new RoomWay(goal, leg.points, leg.kinds, true, true);
            var spot = one.nearest(feet, 0, leg.points.size());
            if (near && (spot.off() > RoomWay.ON || spot.off() > 1.5 && sheet != null && !sheet.walk.joined(feet, spot.point()))) continue;
            double length = spot.off() * (near ? 1 : 1.5) + one.left(spot);
            if (length >= least) continue;
            least = length;
            best = one;
        }
        return best;
    }
}
