package io.github.maltenn.skyblockultimate.core.world;

import static io.github.maltenn.skyblockultimate.core.world.TerrainChunk.BODY;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * The best way over the real ground ({@link TerrainMap}), with the known ways ({@link WalkGraph}, {@link MappedGround})
 * where the ground was never loaded and for pads. Costs are blocks walked; jumps, water, ladders and falls cost more.
 * For the background worker: a long way takes some milliseconds. Holds no more than the last search needed.
 */
final class TerrainSearch {
    /** What a player gets up in one jump, and up without one, in sixteenths. */
    private static final int JUMP = 20, STEP = 9, BLOCK = 16;
    /** Falls: the most taken, and what hurts. */
    private static final int FALL = 160, SOFT = 52;
    private static final double JUMPING = 0.7, OVER_GAP = 1.5, WETTER = 1.3, SWIMMING = 2, CLIMBING = 2.5, RIM = 0.03;
    /** Changing to a known way and back, and what such a way counts as where the ground itself was seen. */
    private static final double SWITCH = 1, UNSEEN = 1.05, SEEN = 1.3, PAD = 10;
    /** How near to the target counts as there, and what a wall in between counts. */
    private static final int NEAR = 4;
    private static final double WALLED = 12;
    /** Half a player and a little air. */
    private static final double WIDE = 0.4;
    private static final double SAMPLE = 0.35, LONGEST = 64, PIECE = 4, UNEVEN = 0.6;
    /** Steps go in eight directions only: that much longer than a real walk, on average. */
    private static final double CORNERS = 0.96;
    /** Places looked at before giving up. */
    static final int PATIENCE = 600_000;
    private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1}, DZ = {0, 0, 1, -1, 1, -1, 1, -1};
    private static final byte WALK = 0, SNAP = 1, OWN = 2, STEPPED = 3, HOP = 4;

    /** Everything one search needs. The graph and the mapped ground are copies nobody changes. */
    record Task(TerrainMap map, WalkGraph graph, MappedGround mapped, Vec3 feet, double x, double y, double z, WalkAvoid avoid,
            BooleanSupplier dropped) {}

    /** Visited places: what they are, the cost to get there, from where and how, and where they stand in the queue. */
    private long[] keys = new long[1 << 12];
    private double[] cost = new double[1 << 12], guess = new double[1 << 12];
    private int[] from = new int[1 << 12], ref = new int[1 << 12], queue = new int[1 << 12], spot = new int[1 << 12];
    private byte[] how = new byte[1 << 12];
    /** Blocks to get there without what makes them slow, only while {@link #spreading} to several places. */
    private double[] blocks = new double[0];
    private boolean spreading;
    private int[] table = new int[1 << 13];
    private int visited, queued;

    private Task task;
    private TerrainMap map;
    /** Of known places: the floor below each, or 0, and the other way round. */
    private long[] under = new long[0];
    private final Map<Long, int[]> above = new HashMap<>();
    private Object snappedMap, snappedWays, snappedGraph;
    private long snappedVersion;
    /** Pads by what is left after each, and where they begin. */
    private double[] padX = new double[0], padY = new double[0], padZ = new double[0], padRest = new double[0];
    private int pads;
    private final Map<Long, Double> goals = new HashMap<>();
    private final MappedWays.Near near = new MappedWays.Near();
    private final long[] to = new long[32];
    private final double[] price = new double[32];
    /** The last line that was tried, for its heights. */
    private final double[] trackX = new double[256], trackY = new double[256], trackZ = new double[256];
    private int tracked;

    int visited() { return visited; }

    /** Null when no way leads all the way to the target. */
    WalkWay find(Task next) {
        task = next;
        map = next.map;
        try {
            return search();
        } finally {
            task = null;
            goals.clear();
            if (keys.length > 1 << 16) shrink();
        }
    }

    /**
     * Blocks to walk to each of several places, by one search. Infinite where no way leads, or none that costs at most
     * this. The target of the task does not count.
     */
    double[] lengths(Task next, List<Vec3> places, double most) {
        double[] cheapest = new double[places.size()], lengths = new double[places.size()];
        Arrays.fill(cheapest, Double.POSITIVE_INFINITY);
        Arrays.fill(lengths, Double.POSITIVE_INFINITY);
        map = next.map;
        spreading = true;
        try {
            visited = queued = 0;
            Arrays.fill(table, 0);
            blocks = new double[keys.length];
            task = next;
            if (task.avoid != null) task.avoid.stand(task.feet);
            long start = standing(task.feet.x(), task.feet.y(), task.feet.z(), JUMP / 2, 4 * BLOCK);
            if (start == 0) return lengths;
            snap();
            // Which places end at a floor, and what is left from there.
            var ends = new HashMap<Long, List<End>>();
            boolean[] open = new boolean[places.size()];
            for (int i = 0; i < places.size(); i++) {
                Vec3 to = places.get(i);
                task = new Task(map, next.graph, next.mapped, next.feet, to.x(), to.y(), to.z(), next.avoid, next.dropped);
                goals.clear();
                goals();
                open[i] = !goals.isEmpty();
                for (var goal : goals.entrySet()) ends.computeIfAbsent(goal.getKey(), ignored -> new ArrayList<>(1)).add(new End(i, goal.getValue()));
            }
            goals.clear();
            for (long key : ends.keySet()) goals.put(key, 0.0);
            if (goals.isEmpty()) return lengths;
            pads();
            reach(start, 0, -1, WALK, 0);
            double worst = most;
            while (queued > 0) {
                int at = pop();
                if (cost[at] >= worst || visited > PATIENCE || (visited & 1023) == 0 && next.dropped.getAsBoolean()) break;
                var here = ends.get(keys[at]);
                if (here != null) {
                    for (End end : here) {
                        if (cost[at] + end.left >= cheapest[end.place]) continue;
                        cheapest[end.place] = cost[at] + end.left;
                        lengths[end.place] = blocks[at] + end.left;
                    }
                    double last = 0;
                    for (int i = 0; i < open.length; i++) if (open[i]) last = Math.max(last, cheapest[i]);
                    worst = Math.min(most, last);
                }
                if (keys[at] > 0) walk(at);
                else known(at);
            }
            return lengths;
        } finally {
            task = null;
            goals.clear();
            spreading = false;
            blocks = new double[0];
            if (keys.length > 1 << 16) shrink();
        }
    }

    private record End(int place, double left) {}

    private void shrink() {
        int room = 1 << 12;
        keys = new long[room];
        cost = new double[room];
        guess = new double[room];
        from = new int[room];
        ref = new int[room];
        queue = new int[room];
        spot = new int[room];
        how = new byte[room];
        table = new int[2 * room];
    }

    private WalkWay search() {
        visited = queued = 0;
        Arrays.fill(table, 0);
        if (task.avoid != null) task.avoid.stand(task.feet);
        long start = standing(task.feet.x(), task.feet.y(), task.feet.z(), JUMP / 2, 4 * BLOCK);
        if (start == 0) return null;
        snap();
        goals();
        if (goals.isEmpty()) return null;
        pads();
        reach(start, 0, -1, WALK, 0);
        double best = Double.POSITIVE_INFINITY;
        int end = -1;
        while (queued > 0) {
            int at = pop();
            if (guess[at] >= best) break;
            if (visited > PATIENCE || (visited & 1023) == 0 && task.dropped.getAsBoolean()) return null;
            Double rest = goals.get(keys[at]);
            if (rest != null && cost[at] + rest < best) {
                best = cost[at] + rest;
                end = at;
            }
            if (keys[at] > 0) walk(at);
            else known(at);
        }
        return end < 0 ? null : build(end);
    }

    // Floors. A key holds the block column and which of its floors, always above 0. A known place n is -1 - n.

    private static long key(int x, int z, int floor) {
        return 1L << 62 | (long) (x + 8192) << 40 | (long) (z + 8192) << 20 | floor;
    }

    private static int x(long key) { return (int) (key >> 40 & 0xfffff) - 8192; }
    private static int z(long key) { return (int) (key >> 20 & 0xfffff) - 8192; }
    private static int floor(long key) { return (int) (key & 0xfffff); }
    private static int column(int x, int z) { return (x & 15) + 16 * (z & 15); }

    private double px(long key) { return key > 0 ? x(key) + 0.5 : own(key) ? task.graph.x(place(key)) : task.mapped.ways.x(place(key)); }
    private double py(long key) {
        return key > 0 ? map.chunk(x(key) >> 4, z(key) >> 4).feet(floor(key)) / 16.0
                : own(key) ? task.graph.y(place(key)) : task.mapped.ways.y(place(key));
    }
    private double pz(long key) { return key > 0 ? z(key) + 0.5 : own(key) ? task.graph.z(place(key)) : task.mapped.ways.z(place(key)); }

    private boolean own(long key) { return -1 - key < task.graph.size(); }
    private int place(long key) {
        int n = (int) (-1 - key);
        return n < task.graph.size() ? n : n - task.graph.size();
    }

    private Vec3 at(long key) { return new Vec3(px(key), py(key), pz(key)); }

    /** The floor somebody at this place stands on, or the one below a jump. 0 for none. */
    private long standing(double x, double y, double z, int up, int down) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), h = (int) Math.round(y * 16);
        long found = below(bx, bz, h, up, down);
        if (found != 0) return found;
        double nearest = Double.POSITIVE_INFINITY;
        for (int d = 0; d < 8; d++) {
            long beside = below(bx + DX[d], bz + DZ[d], h, up, down);
            double far = Math.hypot(bx + DX[d] + 0.5 - x, bz + DZ[d] + 0.5 - z);
            if (beside != 0 && far < nearest) {
                nearest = far;
                found = beside;
            }
        }
        return found;
    }

    private long below(int x, int z, int h, int up, int down) {
        var chunk = map.chunk(x >> 4, z >> 4);
        if (chunk == null) return 0;
        int column = column(x, z), best = -1;
        for (int f = chunk.first(column); f < chunk.first(column + 1); f++) {
            int feet = chunk.feet(f);
            if (feet <= h + up && feet >= h - down && feet + chunk.room(f) >= h && (best < 0 || Math.abs(feet - h) < Math.abs(chunk.feet(best) - h))) best = f;
        }
        return best < 0 ? 0 : key(x, z, best);
    }

    /** Whether a body fits into this column with its feet at a height. A column without any floor counts as closed. */
    private boolean open(int x, int z, int h) {
        var chunk = map.chunk(x >> 4, z >> 4);
        if (chunk == null) return false;
        int column = column(x, z);
        for (int f = chunk.first(column); f < chunk.first(column + 1); f++) {
            int feet = chunk.feet(f);
            if (feet <= h + (chunk.kind(f) == TerrainChunk.STEPS ? BLOCK : STEP) && feet + chunk.room(f) >= h + BODY) return true;
        }
        return false;
    }

    private static double slow(byte kind) {
        return switch (kind) {
            case TerrainChunk.WET -> WETTER;
            case TerrainChunk.SWIM -> SWIMMING;
            case TerrainChunk.CLIMB -> CLIMBING;
            default -> 1;
        };
    }

    private void walk(int at) {
        long key = keys[at];
        int x = x(key), z = z(key), floor = floor(key);
        var chunk = map.chunk(x >> 4, z >> 4);
        int h = chunk.feet(floor), room = chunk.room(floor);
        byte kind = chunk.kind(floor);
        int count = 0, level = 0;
        for (int d = 0; d < 8; d++) {
            int nx = x + DX[d], nz = z + DZ[d];
            var other = nx >> 4 == x >> 4 && nz >> 4 == z >> 4 ? chunk : map.chunk(nx >> 4, nz >> 4);
            if (other == null) continue;
            boolean straight = d < 4, even = false, gap = false;
            double side = straight ? 1 : Math.sqrt(2);
            int column = column(nx, nz), lowest = count;
            // The highest that can be reached: a ladder has a floor in every block.
            for (int f = other.first(column); f < other.first(column + 1); f++) {
                int feet = other.feet(f), rise = feet - h;
                if (rise > JUMP) break;
                byte as = other.kind(f);
                if (rise > 0 ? room < rise + BODY : other.room(f) < BODY - rise) continue;
                if (-rise > (as == TerrainChunk.SWIM ? 2 * FALL : straight ? FALL : JUMP)) continue;
                if (!straight && !(open(nx, z, Math.max(h, feet)) && open(x, nz, Math.max(h, feet)))) continue;
                even = rise >= -JUMP;
                gap = !even;
                count = lowest;
                to[count] = key(nx, nz, f);
                price[count++] = price(side, rise, kind, as);
            }
            if (even) level++;
            else if (gap && kind != TerrainChunk.SWIM && kind != TerrainChunk.CLIMB && room >= BODY + JUMP && open(nx, nz, h + 12)) {
                count = hop(x + 2 * DX[d], z + 2 * DZ[d], h, count);
            }
        }
        // Up and down a ladder.
        int column = column(x, z);
        for (int f = Math.max(chunk.first(column), floor - 1); f <= Math.min(chunk.first(column + 1) - 1, floor + 1); f++) {
            int rise = chunk.feet(f) - h;
            if (f == floor || Math.abs(rise) > BLOCK || kind != TerrainChunk.CLIMB && chunk.kind(f) != TerrainChunk.CLIMB) continue;
            to[count] = key(x, z, f);
            price[count++] = CLIMBING * Math.abs(rise) / 16.0;
        }
        // A little away from walls and edges where there is room.
        double rim = 1 + RIM * (8 - level), here = cost[at];
        for (int i = 0; i < count; i++) {
            if (onPad(to[i]) || !clear(key, to[i])) continue;
            reach(to[i], here + price[i] * rim, at, WALK, 0);
        }
        int[] over = above.get(key);
        if (over != null) for (int n : over) {
            long place = -1L - n;
            if (clear(key, place)) reach(place, here + SWITCH + apart(key, place), at, SNAP, 0);
        }
    }

    /** Over a gap of one block, landing about as high. */
    private int hop(int x, int z, int h, int count) {
        var chunk = map.chunk(x >> 4, z >> 4);
        if (chunk == null) return count;
        int column = column(x, z);
        for (int f = chunk.first(column); f < chunk.first(column + 1); f++) {
            int rise = chunk.feet(f) - h;
            if (rise > 0 || rise < -JUMP || chunk.room(f) < BODY + 12 - rise || chunk.kind(f) > TerrainChunk.WET) continue;
            to[count] = key(x, z, f);
            price[count++] = Math.hypot(2, rise / 16.0) + OVER_GAP;
            break;
        }
        return count;
    }

    private static double price(double side, int rise, byte from, byte to) {
        double up = rise / 16.0, length = Math.sqrt(side * side + up * up) * Math.max(slow(from), slow(to));
        if (rise > STEP && from != TerrainChunk.STEPS && to != TerrainChunk.STEPS && from != TerrainChunk.CLIMB) length += JUMPING;
        if (-rise > SOFT && to != TerrainChunk.SWIM) length += (-rise - SOFT) / 16.0;
        return length;
    }

    private boolean clear(long a, long b) {
        return task.avoid == null || task.avoid.open(px(a), py(a), pz(a), px(b), py(b), pz(b));
    }

    /** Stepping on a pad by accident throws the player somewhere else. */
    private boolean onPad(long key) {
        for (int i = 0; i < pads; i++) {
            if (Math.abs(padX[i] - x(key) - 0.5) < 1.6 && Math.abs(padZ[i] - z(key) - 0.5) < 1.6 && Math.abs(padY[i] - py(key)) < 2
                    && !goals.containsKey(key)) return true;
        }
        return false;
    }

    private double apart(long a, long b) {
        double dx = px(a) - px(b), dy = py(a) - py(b), dz = pz(a) - pz(b);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // Known ways.

    private void known(int at) {
        long key = keys[at];
        int n = (int) (-1 - key), walked = task.graph.size();
        double here = cost[at];
        if (under[n] != 0 && clear(key, under[n])) reach(under[n], here + SWITCH + apart(key, under[n]), at, SNAP, 0);
        if (n < walked) {
            for (int s = 0; s < WalkGraph.DEGREE; s++) {
                int next = task.graph.link(n, s);
                if (next < 0) break;
                if (clear(key, -1L - next)) reach(-1L - next, here + task.graph.distance(n, next), at, OWN, next);
            }
            return;
        }
        var ways = task.mapped.ways;
        int place = n - walked;
        for (int step = ways.first(place); step < ways.first(place + 1); step++) {
            int next = walked + ways.to(step);
            if (!task.mapped.open(step) || !clear(key, -1L - next)) continue;
            boolean leap = ways.leap(step);
            double length = leap ? PAD : ways.cost(step) * (under[n] != 0 && under[next] != 0 ? SEEN : UNSEEN);
            reach(-1L - next, here + length, at, leap ? HOP : STEPPED, step);
        }
    }

    /** Which floor each known place stands on. Kept while neither changes. */
    private void snap() {
        var ways = task.mapped == null ? null : task.mapped.ways;
        if (snappedMap == map && snappedVersion == map.version() && snappedWays == ways && snappedGraph == task.graph) return;
        snappedMap = map;
        snappedVersion = map.version();
        snappedWays = ways;
        snappedGraph = task.graph;
        int walked = task.graph.size();
        under = new long[walked + (ways == null ? 0 : ways.size())];
        above.clear();
        for (int n = 0; n < under.length; n++) {
            long key = -1L - n;
            under[n] = standing(px(key), py(key), pz(key), BLOCK, BLOCK);
            if (under[n] == 0) continue;
            int[] before = above.get(under[n]);
            int[] more = before == null ? new int[1] : Arrays.copyOf(before, before.length + 1);
            more[more.length - 1] = n;
            above.put(under[n], more);
        }
    }

    private void goals() {
        double x = task.x, y = task.y, z = task.z;
        boolean column = Double.isNaN(y);
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), around = column ? 1 : NEAR;
        for (int gx = bx - around; gx <= bx + around; gx++) {
            for (int gz = bz - around; gz <= bz + around; gz++) {
                double side = Math.hypot(gx + 0.5 - x, gz + 0.5 - z);
                var chunk = map.chunk(gx >> 4, gz >> 4);
                if (chunk == null || side > NEAR) continue;
                int at = column(gx, gz);
                for (int f = chunk.first(at); f < chunk.first(at + 1); f++) {
                    double up = column ? 0 : chunk.feet(f) / 16.0 - y;
                    if (up > 2.5 || up < -5) continue;
                    long key = key(gx, gz, f);
                    double left = side * 1.5 + Math.abs(up);
                    if (side > 1.5 && !towards(key, x, z, side)) left += WALLED;
                    if (task.avoid != null && !task.avoid.open(px(key), py(key), pz(key), x, column ? py(key) + 1 : y, z)) continue;
                    goals.put(key, left);
                }
            }
        }
        if (!goals.isEmpty()) return;
        for (int n = 0; n < task.graph.size(); n++) {
            double left = task.graph.distance(n, x, y, z);
            if (left <= NEAR) goals.put(-1L - n, left);
        }
        if (task.mapped == null) return;
        var ways = task.mapped.ways;
        ways.near(x, y, z, NEAR, NEAR, near);
        for (int i = 0; i < near.count; i++) {
            int step = near.step[i];
            double beside = near.beside[i], length = ways.cost(step) * UNSEEN;
            if (task.mapped.open(step)) goals.merge(mapped(ways.from(step)), beside + length * near.along[i], Math::min);
            if (task.mapped.open(ways.twin(step))) goals.merge(mapped(ways.to(step)), beside + length * (1 - near.along[i]), Math::min);
        }
    }

    private long mapped(int place) { return -1L - task.graph.size() - place; }

    /** Whether nothing stands between this floor and the block in front of the target. */
    private boolean towards(long key, double x, double z, double side) {
        double t = Math.max(0, side - 1.3) / side, fx = px(key), fz = pz(key);
        int h = (int) Math.round(py(key) * 16);
        for (double s = SAMPLE; s < side * t; s += SAMPLE) {
            if (!open((int) Math.floor(fx + (x - fx) * s / side), (int) Math.floor(fz + (z - fz) * s / side), h)) return false;
        }
        return true;
    }

    /** For every pad, the least that is left once it was taken, also by way of others. */
    private void pads() {
        pads = 0;
        if (task.mapped == null) return;
        var ways = task.mapped.ways;
        var steps = new ArrayList<Integer>();
        for (int step = 0; step < ways.steps(); step++) if (ways.leap(step) && task.mapped.open(step)) steps.add(step);
        if (padX.length < steps.size()) {
            padX = new double[steps.size()];
            padY = new double[steps.size()];
            padZ = new double[steps.size()];
            padRest = new double[steps.size()];
        }
        for (int step : steps) {
            int a = ways.from(step);
            padX[pads] = ways.x(a);
            padY[pads] = ways.y(a);
            padZ[pads] = ways.z(a);
            padRest[pads++] = PAD + left(ways.x(ways.to(step)), ways.y(ways.to(step)), ways.z(ways.to(step)));
        }
        for (int round = 0; round < pads; round++) {
            for (int i = 0; i < pads; i++) {
                int b = ways.to(steps.get(i));
                for (int j = 0; j < pads; j++) {
                    double dx = ways.x(b) - padX[j], dy = ways.y(b) - padY[j], dz = ways.z(b) - padZ[j];
                    padRest[i] = Math.min(padRest[i], PAD + Math.sqrt(dx * dx + dy * dy + dz * dz) + padRest[j]);
                }
            }
        }
    }

    private double left(double x, double y, double z) {
        double dx = x - task.x, dy = Double.isNaN(task.y) ? 0 : y - task.y, dz = z - task.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Never more than what is really left. */
    private double guess(long key) {
        if (spreading) return 0;
        double x = px(key), y = py(key), z = pz(key), least = left(x, y, z);
        for (int i = 0; i < pads; i++) {
            if (padRest[i] >= least) continue;
            double dx = x - padX[i], dy = y - padY[i], dz = z - padZ[i];
            least = Math.min(least, padRest[i] + Math.sqrt(dx * dx + dy * dy + dz * dz));
        }
        return least;
    }

    // The queue.

    private void reach(long key, double total, int before, byte way, int step) {
        int at = slot(key);
        if (at < 0) {
            at = add(key);
            guess[at] = guess(key);
        } else if (total >= cost[at]) return;
        guess[at] += total - cost[at];
        if (spreading && before >= 0) {
            blocks[at] = blocks[before] + (way == HOP ? PAD : way == WALK ? CORNERS * apart(keys[before], key) : apart(keys[before], key));
        }
        cost[at] = total;
        from[at] = before;
        how[at] = way;
        ref[at] = step;
        push(at);
    }

    private static int hash(long key) { return (int) (key * 0x9e3779b97f4a7c15L >>> 32); }

    private int slot(long key) {
        for (int i = hash(key) & table.length - 1; table[i] != 0; i = i + 1 & table.length - 1) {
            if (keys[table[i] - 1] == key) return table[i] - 1;
        }
        return -1;
    }

    private int add(long key) {
        if (visited == keys.length) {
            int room = visited * 2;
            keys = Arrays.copyOf(keys, room);
            cost = Arrays.copyOf(cost, room);
            guess = Arrays.copyOf(guess, room);
            from = Arrays.copyOf(from, room);
            ref = Arrays.copyOf(ref, room);
            queue = Arrays.copyOf(queue, room);
            spot = Arrays.copyOf(spot, room);
            how = Arrays.copyOf(how, room);
            if (spreading) blocks = Arrays.copyOf(blocks, room);
            table = new int[2 * room];
            for (int n = 0; n < visited; n++) index(n);
        }
        int at = visited++;
        keys[at] = key;
        cost[at] = 0;
        spot[at] = -1;
        index(at);
        return at;
    }

    private void index(int at) {
        int i = hash(keys[at]) & table.length - 1;
        while (table[i] != 0) i = i + 1 & table.length - 1;
        table[i] = at + 1;
    }

    private void push(int node) {
        int at = spot[node] < 0 ? queued++ : spot[node];
        while (at > 0 && guess[queue[(at - 1) / 2]] > guess[node]) {
            put(at, queue[(at - 1) / 2]);
            at = (at - 1) / 2;
        }
        put(at, node);
    }

    private int pop() {
        int top = queue[0], last = queue[--queued], at = 0;
        spot[top] = -1;
        while (2 * at + 1 < queued) {
            int child = 2 * at + 1;
            if (child + 1 < queued && guess[queue[child + 1]] < guess[queue[child]]) child++;
            if (guess[queue[child]] >= guess[last]) break;
            put(at, queue[child]);
            at = child;
        }
        if (queued > 0) put(at, last);
        return top;
    }

    private void put(int at, int node) {
        queue[at] = node;
        spot[node] = at;
    }

    // From visited places to a line a player can follow.

    private WalkWay build(int end) {
        int count = 0;
        for (int n = end; n >= 0; n = from[n]) count++;
        int[] nodes = new int[count];
        for (int n = end; n >= 0; n = from[n]) nodes[--count] = n;
        Vec3 first = at(keys[nodes[0]]);
        var way = new WalkWay(first.distanceTo(task.feet));
        way.add(first, Ground.WALKED, WalkWay.TERRAIN, -1, -1);
        for (int i = 0; i < nodes.length - 1; ) {
            int next = nodes[i + 1];
            long here = keys[nodes[i]], there = keys[next];
            if (how[next] != WALK) {
                Vec3 to = at(there);
                switch (how[next]) {
                    case OWN -> way.add(to, Ground.WALKED, WalkWay.OWN, place(here), ref[next]);
                    case HOP -> way.add(to, Ground.LEAP, WalkWay.STEP, ref[next], -1);
                    case STEPPED -> way.mapped(to, WalkWay.STEP, ref[next]);
                    default -> seen(way, to);
                }
                i++;
                continue;
            }
            int far = i + 1;
            while (far + 1 < nodes.length && how[nodes[far + 1]] == WALK && line(here, keys[nodes[far + 1]])) far++;
            if (far > i + 1 || line(here, there)) {
                line(here, keys[nodes[far]]);
                track(way);
            } else {
                // Down a ladder the points between say nothing.
                while (far + 1 < nodes.length && how[nodes[far + 1]] == WALK && above(here, keys[nodes[far]]) && above(here, keys[nodes[far + 1]])
                        && Math.abs(py(keys[nodes[far + 1]]) - py(here)) <= PIECE) far++;
                seen(way, at(keys[nodes[far]]));
            }
            i = far;
        }
        return way;
    }

    private static boolean above(long a, long b) { return x(a) == x(b) && z(a) == z(b); }

    private static void seen(WalkWay way, Vec3 to) {
        if (way.points.getLast().distanceTo(to) >= 0.05) way.add(to, Ground.WALKED, WalkWay.TERRAIN, -1, -1);
    }

    /** Whether a player can walk or swim straight from one floor to the other without a jump, and how high the ground is. */
    private boolean line(long a, long b) {
        double ax = px(a), az = pz(a), bx = px(b), bz = pz(b), length = Math.hypot(bx - ax, bz - az);
        if (length > LONGEST || task.avoid != null && !clear(a, b)) return false;
        boolean swim = kind(a) == TerrainChunk.SWIM;
        int parts = Math.max(1, (int) Math.ceil(length / SAMPLE)), h = (int) Math.round(py(a) * 16), end = (int) Math.round(py(b) * 16);
        byte kind = kind(a);
        if (kind == TerrainChunk.CLIMB) return false;
        tracked = 0;
        for (int i = 0; i <= parts; i++) {
            double t = i / (double) parts, x = ax + (bx - ax) * t, z = az + (bz - az) * t;
            int cx = (int) Math.floor(x), cz = (int) Math.floor(z);
            var chunk = map.chunk(cx >> 4, cz >> 4);
            if (chunk == null) return false;
            int column = column(cx, cz), floor = -1;
            for (int f = chunk.first(column); f < chunk.first(column + 1); f++) {
                byte as = chunk.kind(f);
                if (swim != (as == TerrainChunk.SWIM) || as == TerrainChunk.CLIMB) continue;
                int rise = chunk.feet(f) - h;
                boolean stairs = as == TerrainChunk.STEPS || kind == TerrainChunk.STEPS;
                if (rise <= (stairs ? BLOCK : STEP) && rise >= -BLOCK && chunk.feet(f) + chunk.room(f) >= h + BODY) floor = f;
            }
            if (floor < 0) return false;
            h = chunk.feet(floor);
            kind = chunk.kind(floor);
            for (int c = 4; c < 8; c++) {
                int sx = (int) Math.floor(x + WIDE * DX[c]), sz = (int) Math.floor(z + WIDE * DZ[c]);
                if ((sx != cx || sz != cz) && !open(sx, sz, h)) return false;
            }
            trackX[tracked] = x;
            trackY[tracked] = h / 16.0;
            trackZ[tracked++] = z;
        }
        return h == end;
    }

    private byte kind(long key) { return map.chunk(x(key) >> 4, z(key) >> 4).kind(floor(key)); }

    /** Points along the last line: as few as show its hills. */
    private void track(WalkWay way) {
        int from = 0;
        while (from < tracked - 1) {
            int to = from + 1;
            while (to + 1 < tracked && even(from, to + 1)) to++;
            seen(way, new Vec3(trackX[to], trackY[to], trackZ[to]));
            from = to;
        }
    }

    private boolean even(int from, int to) {
        if (Math.hypot(trackX[to] - trackX[from], trackZ[to] - trackZ[from]) > PIECE) return false;
        for (int i = from + 1; i < to; i++) {
            double t = (i - from) / (double) (to - from);
            if (Math.abs(trackY[from] + (trackY[to] - trackY[from]) * t - trackY[i]) > UNEVEN) return false;
        }
        return true;
    }

    /** Blocks along a way, a pad as ten. */
    static double length(List<Vec3> points, List<Ground> ground) {
        double length = 0;
        for (int i = 1; i < points.size(); i++) length += ground.get(i) == Ground.LEAP ? PAD : points.get(i - 1).distanceTo(points.get(i));
        return length;
    }
}
