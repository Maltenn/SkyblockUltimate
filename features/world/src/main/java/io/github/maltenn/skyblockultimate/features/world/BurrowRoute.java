package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import io.github.maltenn.skyblockultimate.features.world.HubLandings.Landing;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Stateful workspace for one tracker. The player is the extra origin at index n. */
final class BurrowRoute {
    record Rules(boolean ignoreHeight, double warpCost, double warpMinDistance, double gainPercent,
                 double minGain, boolean chainEndLast, double endExtra, TravelTimes costs, int free, int doubling) {
        Rules(boolean ignoreHeight, double warpCost, double warpMinDistance, double gainPercent,
              double minGain, boolean chainEndLast, double endExtra) {
            this(ignoreHeight, warpCost, warpMinDistance, gainPercent, minGain, chainEndLast, endExtra, null, 0, 0);
        }

        double rate() { return costs == null ? 1 : costs.rate(); }
        double flight(double blocks) { return costs == null ? blocks : TravelTimes.START + blocks * rate(); }
        double blocks(double total, int legs) { return costs == null ? total : (total - legs * TravelTimes.START) / rate(); }

        boolean wins(double cost, double held) {
            return cost < held && held - cost >= minGain * rate() && 100 * (held - cost) >= gainPercent * held;
        }
    }
    record Plan(List<Burrow> order, String firstWarp, double length, double firstLegCost) {}

    private static final int EXACT = 9;
    static final int LIMIT = 64 + 1 + BurrowChains.MAX_CHAINS; // clusters, the guess and one more of every other chain
    // Almost 100 KB together. Made at the first route of two stops, since most Hub visits have none.
    private double[] legs, dp;
    private int[] next;
    private final String[] warps = new String[LIMIT];
    private final int[] path = new int[LIMIT], fixed = new int[LIMIT], trial = new int[LIMIT];
    private final boolean[] ends = new boolean[LIMIT];
    private List<Burrow> stops = List.of();
    private List<Landing> landings;
    private Vec3 origin;
    private Rules rules;
    private Plan last;
    private int n, radius, operations;
    private boolean nearest;
    private final double[] weights = new double[LIMIT], subsets = new double[1 << EXACT];
    private double[] extras = new double[0];
    private double rate, totalWeight, minimum;
    private long nextAge;

    private boolean stableCosts() {
        if (rules.costs == null) return true;
        if (Math.abs(rate - rules.rate()) > .02 * rate) return false;
        for (int i = 0; i < landings.size(); i++)
            if (Math.abs(extras[i] - rules.costs.extra(landings.get(i).id())) > .02 * extras[i]) return false;
        return true;
    }

    private void prepare(long now) {
        rate = rules.rate();
        minimum = rules.flight(rules.warpMinDistance);
        if (extras.length < landings.size()) extras = new double[landings.size()];
        for (int i = 0; i < landings.size(); i++) {
            Landing landing = landings.get(i);
            extras[i] = rules.costs == null ? rules.warpCost + landing.extra() : rules.costs.extra(landing.id());
        }
        totalWeight = 0;
        nextAge = Long.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            long age = (now - stops.get(i).first()) / 1000 - rules.free;
            weights[i] = rules.doubling == 0 ? 1 : 1 + Math.clamp((double) age / rules.doubling, 0, 2);
            if (rules.doubling > 0 && weights[i] < 3)
                nextAge = Math.min(nextAge, stops.get(i).first() + (rules.free + Math.max(0, age) + 1) * 1000);
            totalWeight += weights[i];
        }
    }

    int operations() { return operations; }

    void reset() {
        last = null;
        stops = List.of();
    }

    Plan plan(List<Burrow> all, boolean[] flags, int uncertainty, Vec3 player,
              List<Landing> usable, Rules options, boolean greedy) {
        return plan(all, flags, uncertainty, player, usable, options, greedy, 0);
    }

    Plan plan(List<Burrow> all, boolean[] flags, int uncertainty, Vec3 player,
              List<Landing> usable, Rules options, boolean greedy, long now) {
        operations = 0;
        if (all.isEmpty()) {
            reset();
            return new Plan(List.of(), null, 0, 0);
        }
        if (last != null && nearest == greedy && rules.equals(options) && landings.equals(usable)
                && radius == uncertainty && origin.distanceTo(player) < 3 && sameStops(all, flags)
                && now < nextAge && stableCosts() && warpStillUseful(player)) return last;

        String previous = last == null ? null : last.order.getFirst().id();
        n = all.size();
        stops = List.copyOf(all);
        System.arraycopy(flags, 0, ends, 0, n);
        radius = uncertainty;
        origin = player;
        rules = options;
        landings = usable;
        nearest = greedy;
        prepare(now);
        if (greedy || n < 2) {
            var order = BurrowOrder.order(all, player, previous, n);
            double length = 0;
            Vec3 from = player;
            for (Burrow b : order) {
                length += rules.flight(from.distanceTo(b.centre()));
                from = b.centre();
            }
            return last = new Plan(order, null, length, rules.flight(player.distanceTo(order.getFirst().centre())));
        }

        if (legs == null) legs = new double[(LIMIT + 1) * LIMIT];
        int held = -1;
        for (int i = 0; i < n; i++) {
            if (last != null && last.order.size() >= 2 && stops.get(i).id().equals(previous)) held = i;
            fillColumn(i);
        }
        if (n <= EXACT) buildTable();
        solve(path, -1);
        if (held >= 0 && path[0] != held) {
            solve(fixed, held);
            // Compare weighted means so the margin is independent of total weight.
            if (!rules.wins(score(path) / totalWeight, score(fixed) / totalWeight)) System.arraycopy(fixed, 0, path, 0, n);
        }
        if (rules.chainEndLast) deferEnds();
        var order = new ArrayList<Burrow>(n);
        for (int i = 0; i < n; i++) order.add(stops.get(path[i]));
        int first = path[0];
        double best = leg(n, first);
        String warp = warps[first];
        if (first == held) {
            double fly = distance(origin, first);
            double old = fly;
            if (last.firstWarp != null && fly > minimum) {
                for (int i = 0; i < usable.size(); i++)
                    if (usable.get(i).id().equals(last.firstWarp) && !onLanding(i, origin))
                        old = Math.min(old, warpCost(i, first));
            }
            old += penalty(first);
            if ((last.firstWarp == null || old < fly + penalty(first)) && !rules.wins(best, old)) {
                best = old;
                warp = last.firstWarp;
            }
        }
        return last = new Plan(List.copyOf(order), warp, length(path) - leg(n, first) + best, best);
    }

    private boolean warpStillUseful(Vec3 player) {
        if (last.firstWarp == null) return true;
        Burrow first = last.order.getFirst();
        for (int i = 0; i < landings.size(); i++)
            if (landings.get(i).id().equals(last.firstWarp) && onLanding(i, player)) return false;
        double fly = distance(player, stops.indexOf(first));
        return fly > minimum && fly + (area(first) ? radius * rate : 0) > last.firstLegCost;
    }

    private boolean sameStops(List<Burrow> all, boolean[] flags) {
        if (all.size() != n) return false;
        for (int i = 0; i < n; i++) {
            Burrow a = all.get(i), b = stops.get(i);
            if (!a.id().equals(b.id()) || !a.centre().equals(b.centre())
                    || (rules.doubling > 0 && a.first() != b.first()) || a.kind() != b.kind() || flags[i] != ends[i]) return false;
        }
        return true;
    }

    private double distance(Vec3 from, int to) {
        Vec3 there = stops.get(to).centre();
        double fly = rules.flight(WarpPlanner.distance(from, there, rules.ignoreHeight));
        return rules.costs == null ? fly : fly + rules.costs.detour(from, there);
    }

    private double penalty(int to) { return area(stops.get(to)) ? radius * rate : 0; }

    /** Only the newest guess can be an area. */
    private static boolean area(Burrow b) { return b.id().equals(SpadeGuess.ID); }

    private boolean onLanding(int i, Vec3 player) {
        return player.distanceTo(landings.get(i).point()) <= 3;
    }

    private double warpCost(int i, int to) {
        return extras[i] + distance(landings.get(i).point(), to);
    }

    private void fillColumn(int to) {
        double best = Double.POSITIVE_INFINITY;
        int chosen = -1;
        for (int i = 0; i < landings.size(); i++) {
            double cost = warpCost(i, to);
            if (cost < best) {
                best = cost;
                chosen = i;
            }
        }
        for (int from = 0; from <= n; from++) {
            double fly = distance(from == n ? origin : stops.get(from).centre(), to);
            boolean warp = fly > minimum && best < fly && (from != n || !onLanding(chosen, origin));
            legs[from * n + to] = (warp ? best : fly) + penalty(to);
            if (from == n) warps[to] = warp ? landings.get(chosen).id() : null;
        }
    }

    private double leg(int from, int to) { return legs[from * n + to]; }

    // dp[remaining, from] excludes the arrival at from. Every remaining arrival pays the next leg.
    private void buildTable() {
        if (dp == null) {
            dp = new double[EXACT << EXACT];
            next = new int[dp.length];
        }
        Arrays.fill(dp, 0, n, 0);
        for (int mask = 1; mask < (1 << n); mask++) {
            double count = subsets[mask] = subsets[mask & (mask - 1)] + weights[Integer.numberOfTrailingZeros(mask)];
            for (int from = 0; from < n; from++) {
                if ((mask & (1 << from)) != 0) continue;
                int index = mask * n + from;
                dp[index] = Double.POSITIVE_INFINITY;
                for (int bits = mask; bits != 0; bits &= bits - 1) {
                    int to = Integer.numberOfTrailingZeros(bits);
                    double cost = count * leg(from, to) + dp[(mask ^ (1 << to)) * n + to];
                    if (cost < dp[index]) {
                        dp[index] = cost;
                        next[index] = to;
                    }
                }
            }
        }
    }

    private void solve(int[] out, int first) {
        if (n > EXACT) {
            improve(out, first);
            return;
        }
        int mask = (1 << n) - 1;
        if (first < 0) {
            double best = Double.POSITIVE_INFINITY;
            for (int i = 0; i < n; i++) {
                double cost = totalWeight * leg(n, i) + dp[(mask ^ (1 << i)) * n + i];
                if (cost < best) {
                    first = i;
                    best = cost;
                }
            }
        }
        for (int i = 0; i < n; i++) {
            out[i] = first;
            mask ^= 1 << first;
            first = next[mask * n + first];
        }
    }

    private double score(int[] route) {
        double sum = 0;
        double remaining = totalWeight;
        for (int i = 0; i < n; i++) {
            sum += remaining * leg(i == 0 ? n : route[i - 1], route[i]);
            remaining -= weights[route[i]];
        }
        return sum;
    }

    private double length(int[] route) {
        double sum = 0;
        for (int i = 0; i < n; i++) sum += leg(i == 0 ? n : route[i - 1], route[i]);
        return sum;
    }

    // Seed with cheapest legs. Try reversals (2-opt) and single-stop relocations (Or-opt).
    private void improve(int[] out, int first) {
        for (int i = 0; i < n; i++) out[i] = i;
        for (int i = 0; i < n; i++) {
            int from = i == 0 ? n : out[i - 1];
            int pick = i;
            for (int j = i + 1; j < n; j++)
                if (leg(from, out[j]) < leg(from, out[pick])) pick = j;
            if (i == 0 && first >= 0) pick = first;
            int tmp = out[i];
            out[i] = out[pick];
            out[pick] = tmp;
        }
        int start = first < 0 ? 0 : 1;
        double best = score(out);
        for (int pass = 0; pass < 3; pass++) {
            double before = best;
            for (int i = start; i < n; i++) {
                for (int j = start; j < n; j++) {
                    if (i == j) continue;
                    for (int mode = 0; mode < (j > i + 1 ? 2 : 1); mode++) {
                        operations++;
                        System.arraycopy(out, 0, trial, 0, n);
                        if (mode == 0) move(trial, i, j);
                        else for (int k = i; k <= j; k++) trial[k] = out[j - (k - i)];
                        double cost = score(trial);
                        if (cost < best) {
                            best = cost;
                            System.arraycopy(trial, 0, out, 0, n);
                        }
                    }
                }
            }
            if (best == before) break;
        }
    }

    private static void move(int[] route, int i, int j) {
        int stop = route[i];
        if (i < j) System.arraycopy(route, i + 1, route, i, j - i);
        else System.arraycopy(route, j, route, j + 1, i - j);
        route[j] = stop;
    }

    private void deferEnds() {
        double limit = length(path) + rules.endExtra * rate;
        for (int i = n - 2; i >= 0; i--) {
            if (!ends[path[i]]) continue;
            int pick = i;
            for (int j = i + 1; j < n && j <= i + 5; j++) {
                if (ends[path[j]] || distance(stops.get(path[i]).centre(), path[j]) > rules.flight(100)) break;
                System.arraycopy(path, 0, trial, 0, n);
                move(trial, i, j);
                if (length(trial) <= limit) pick = j;
            }
            if (pick != i) move(path, i, pick);
        }
    }
}
