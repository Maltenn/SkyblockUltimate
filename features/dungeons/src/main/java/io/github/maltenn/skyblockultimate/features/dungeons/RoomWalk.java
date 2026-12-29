package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Where one can stand in a room, and the steps from place to place: walking, a jump up one block, a drop, a jump over a
 * gap, ladders and water, and with a Dungeonbreaker straight through a wall or down through a floor. Built a little per
 * call. Heights are sixteenths above the box, costs tenths of a block.
 */
final class RoomWalk {
    private static final int BODY = 29, STEP = 9, JUMP = 20, APEX = 20, FAR = 4;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final double EYE = 1.62, REACH = 4.5;
    /** A list may be a block off, and an item is picked up from one block away. */
    private static final double ITEM = 2.5, DOOR = 2.6;

    /**
     * What taking the pickaxe in hand and every block weigh against walking. Breaking is quick, but the charges are few, so a
     * wall is only broken where that saves a real detour.
     */
    private static final int PICK = 70, BREAK = 8;
    /** Columns of wall and blocks in all that one tunnel may take: half of the 20 charges. */
    private static final int THICK = 5, BLOCKS = 10;

    /** Which blocks may be broken, by their place in the world. */
    interface Diggable { boolean at(int x, int y, int z); }

    /** @param digs per point the blocks to break on the way to it, empty where one walks */
    record Path(List<Vec3> points, List<List<Vec3>> digs) {}

    private final GroundBlocks.Ground ground;
    /** Null without a Dungeonbreaker. */
    private final Diggable digs;
    private final int x0, y0, z0, sx, sy, sz;
    private final boolean[] room;
    /** The first place of every column, the lowest first, and one past the last. */
    private final int[] first;
    private int[] height = new int[2048], column = new int[2048];
    /** Per place its steps to others and from others, each as a chain through the links. */
    private int[] out, in;
    private int[] from = new int[16384], to = new int[16384], nextOut = new int[16384], nextIn = new int[16384];
    /** Below zero where blocks have to be broken first. */
    private short[] cost = new short[16384];
    private int nodes, links, columns, linked;

    /** @param min the lowest corner of the box around the room, its upper corner is max */
    RoomWalk(GroundBlocks.Ground ground, Vec3 min, Vec3 max, Set<Integer> cells) {
        this(ground, min, max, columns(min, max, cells));
    }

    /** @param room from {@link #columns}, which stays the same while the room does */
    RoomWalk(GroundBlocks.Ground ground, Vec3 min, Vec3 max, boolean[] room) {
        this(ground, min, max, room, null);
    }

    /** @param digs the blocks a Dungeonbreaker may take, null without one */
    RoomWalk(GroundBlocks.Ground ground, Vec3 min, Vec3 max, boolean[] room, Diggable digs) {
        this.digs = digs;
        this.ground = ground;
        x0 = (int) min.x();
        y0 = (int) min.y();
        z0 = (int) min.z();
        sx = (int) max.x() - x0 + 1;
        sy = (int) max.y() - y0 + 1;
        sz = (int) max.z() - z0 + 1;
        this.room = room;
        first = new int[room.length + 1];
    }

    /** Which columns of a box belong to the room, x fastest. */
    static boolean[] columns(Vec3 min, Vec3 max, Set<Integer> cells) {
        int x0 = (int) min.x(), z0 = (int) min.z(), sx = (int) max.x() - x0 + 1;
        var room = new boolean[sx * ((int) max.z() - z0 + 1)];
        for (int i = 0; i < room.length; i++) room[i] = belongs(x0 + i % sx, z0 + i / sx, cells);
        return room;
    }

    /** A column of one of the cells, or between cells that both belong to the room. */
    static boolean belongs(int x, int z, Set<Integer> cells) {
        boolean seamX = Math.floorMod(x + 200, 32) == 31, seamZ = Math.floorMod(z + 200, 32) == 31;
        for (int i = 0; i <= (seamX ? 1 : 0); i++)
            for (int k = 0; k <= (seamZ ? 1 : 0); k++)
                if (!cells.contains(RoomGrid.cell(new Vec3(seamX ? x - 1 + 2 * i : x, 0, seamZ ? z - 1 + 2 * k : z)))) return false;
        return true;
    }

    int size() { return nodes; }
    boolean built() { return out != null && linked == nodes; }

    /** @return what is left of the budget, in places looked at */
    int build(int budget) {
        while (columns < room.length && budget > 0) {
            first[columns] = nodes;
            if (room[columns]) {
                stand(columns);
                // A high room has more to read in every column.
                budget -= 1 + sy / 8;
            }
            first[++columns] = nodes;
        }
        if (columns < room.length) return budget;
        if (out == null) {
            out = new int[nodes];
            in = new int[nodes];
            Arrays.fill(out, -1);
            Arrays.fill(in, -1);
        }
        for (; linked < nodes && budget > 0; budget -= digs == null ? 8 : 16) link(linked++);
        return budget;
    }

    private int block(int column, int y) { return ground.at(x0 + column % sx, y0 + y, z0 + column / sx); }

    private void stand(int column) {
        int last = -1;
        for (int y = 0; y < sy; y++) {
            int block = block(column, y);
            int top = block > 0 ? y * 16 + block : block == GroundBlocks.WATER || block == GroundBlocks.LADDER ? y * 16 : -1;
            if (top < 0 || top == last || !clear(column, top, top + BODY)) continue;
            if (nodes == height.length) {
                height = Arrays.copyOf(height, nodes * 2);
                this.column = Arrays.copyOf(this.column, nodes * 2);
            }
            height[nodes] = last = top;
            this.column[nodes++] = column;
        }
    }

    /** Whether nothing fills this part of a column. What ends at its lower edge is the floor. */
    private boolean clear(int column, int low, int high) {
        if (column < 0) return false;
        // From one block lower: a fence is higher than its own block.
        for (int y = Math.max(0, (low >> 4) - 1); y * 16 < high; y++) {
            int block = block(column, y);
            if (block == GroundBlocks.LAVA || block == GroundBlocks.UNKNOWN || block > 0 && y * 16 + block > low) return false;
        }
        return true;
    }

    private boolean floats(int node) {
        int block = block(column[node], height[node] >> 4);
        return block == GroundBlocks.WATER || block == GroundBlocks.LADDER;
    }

    private int side(int column, int dx, int dz) {
        int x = column % sx + dx, z = column / sx + dz;
        return x < 0 || z < 0 || x >= sx || z >= sz || !room[x + sx * z] ? -1 : x + sx * z;
    }

    private void link(int node) {
        int here = column[node], s = height[node];
        for (int[] d : SIDES) {
            int there = side(here, d[0], d[1]);
            if (there < 0) continue;
            boolean slant = d[0] != 0 && d[1] != 0, gap = true;
            for (int next = highest(there, s + JUMP); next >= first[there]; next--) {
                int t = height[next], up = Math.max(s, t);
                boolean free = t > s ? clear(here, t, t + BODY) : clear(there, t, s + BODY);
                if (free && slant) free = clear(side(here, d[0], 0), up, up + BODY) && clear(side(here, 0, d[1]), up, up + BODY);
                if (free) {
                    add(node, next, (slant ? 14 : 10) + (t - s > STEP ? 5 : t < s ? (s - t) / 16 : 0));
                    gap = t < s - JUMP;
                }
                if (free || t <= s) break;
            }
            if (gap && !slant) leap(node, d);
        }
        if (digs != null) {
            for (int side = 0; side < 4; side++) tunnel(node, SIDES[side]);
            shaft(node);
        }
        // Up and down a ladder or through water.
        int above = node + 1;
        if (above < nodes && column[above] == here && height[above] - s <= 16 && floats(node)) {
            add(node, above, 20);
            add(above, node, 15);
        }
    }

    private void leap(int node, int[] d) {
        int here = column[node], s = height[node], high = s + BODY + APEX;
        if (!clear(here, s, high)) return;
        int passed = side(here, d[0], d[1]);
        for (int far = 2; far <= FAR; far++) {
            if (passed < 0 || !clear(passed, s, high)) return;
            int there = side(here, d[0] * far, d[1] * far);
            if (there < 0) return;
            int next = highest(there, far < FAR ? s + 16 : s);
            if (next >= first[there] && height[next] >= s - 48 && clear(there, height[next], high)) {
                add(node, next, far * 10 + 20);
                return;
            }
            passed = there;
        }
    }

    /** Level through a wall, to the first place behind it. */
    private void tunnel(int node, int[] d) {
        int here = column[node], s = height[node], dug = 0;
        for (int far = 1; far <= THICK + 1; far++) {
            int there = side(here, d[0] * far, d[1] * far);
            if (there < 0) return;
            if (clear(there, s, s + BODY)) {
                if (dug == 0) return;
                int next = highest(there, s + STEP);
                if (next >= first[there] && height[next] >= s - 48) add(node, next, -(far * 10 + PICK + dug * BREAK));
                return;
            }
            int blocks = broken(there, s, s + BODY, null);
            if (blocks < 0 || (dug += blocks) > BLOCKS || !floor(there, s)) return;
        }
    }

    /** Straight down to the next place below. */
    private void shaft(int node) {
        int below = node - 1, here = column[node], s = height[node];
        if (below < first[here]) return;
        int dug = broken(here, height[below] + BODY, s, null);
        if (dug > 0 && dug <= THICK) add(node, below, -(Math.min(200, (s - height[below]) / 16) + PICK + dug * BREAK));
    }

    /** How many blocks fill this part of a column, -1 when one of them cannot be broken. */
    private int broken(int column, int low, int high, List<Vec3> into) {
        int count = 0;
        for (int y = Math.max(0, (low >> 4) - 1); y * 16 < high; y++) {
            int block = block(column, y);
            if (block == GroundBlocks.LAVA || block == GroundBlocks.UNKNOWN) return -1;
            if (block <= 0 || y * 16 + block <= low) continue;
            int x = x0 + column % sx, z = z0 + column / sx;
            // Chests, heads and fences are lower or higher than a block. A slab is half of one.
            if (block != 16 && block != 8 || !digs.at(x, y0 + y, z)) return -1;
            if (into != null) into.add(new Vec3(x, y0 + y, z));
            count++;
        }
        return count;
    }

    /** Whether something is left to stand on once the wall above it is gone. */
    private boolean floor(int column, int top) {
        int y = top - 1 >> 4, block = y < 0 ? 0 : block(column, y);
        return block > 0 && y * 16 + block >= top - STEP;
    }

    private List<Vec3> blocks(int a, int b) {
        var out = new ArrayList<Vec3>();
        int from = column[a], to = column[b];
        if (from == to) {
            broken(from, height[b] + BODY, height[a], out);
            // The first one is under the feet.
            return out.reversed();
        }
        int dx = Integer.signum(to % sx - from % sx), dz = Integer.signum(to / sx - from / sx);
        for (int at = from + dx + dz * sx; at != to; at += dx + dz * sx) broken(at, height[a], height[a] + BODY, out);
        return out;
    }

    /** The highest place of a column up to this height, one below its first when there is none. */
    private int highest(int column, int limit) {
        int at = first[column + 1] - 1;
        while (at >= first[column] && height[at] > limit) at--;
        return at;
    }

    private void add(int a, int b, int tenths) {
        if (links == from.length) {
            int size = links * 2;
            from = Arrays.copyOf(from, size);
            to = Arrays.copyOf(to, size);
            nextOut = Arrays.copyOf(nextOut, size);
            nextIn = Arrays.copyOf(nextIn, size);
            cost = Arrays.copyOf(cost, size);
        }
        from[links] = a;
        to[links] = b;
        cost[links] = (short) tenths;
        nextOut[links] = out[a];
        out[a] = links;
        nextIn[links] = in[b];
        in[b] = links++;
    }

    Vec3 position(int node) {
        return new Vec3(x0 + column[node] % sx + .5, y0 + height[node] / 16.0, z0 + column[node] / sx + .5);
    }

    private int columnAt(double x, double z) {
        int i = (int) Math.floor(x) - x0, k = (int) Math.floor(z) - z0;
        return i < 0 || k < 0 || i >= sx || k >= sz || !room[i + sx * k] ? -1 : i + sx * k;
    }

    /** The place below these feet, or beside them for someone on an edge. -1 for none. */
    int under(Vec3 feet) {
        int s = (int) Math.floor((feet.y() - y0) * 16);
        int own = columnAt(feet.x(), feet.z());
        int below = own < 0 ? -1 : highest(own, s + STEP);
        if (own >= 0 && below < first[own]) below = -1;
        if (below >= 0 && s - height[below] <= 24) return below;
        int best = below;
        double near = 1.4;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int c = columnAt(feet.x() + dx, feet.z() + dz);
                if (c < 0) continue;
                int at = highest(c, s + STEP);
                if (at < first[c] || s - height[at] > 24) continue;
                var p = position(at);
                double off = Math.hypot(p.x() - feet.x(), p.z() - feet.z());
                if (off >= near) continue;
                near = off;
                best = at;
            }
        }
        return best;
    }

    /** The places a secret can be taken from. The first number of each pair is the place, the second what is left to go. */
    List<int[]> beside(String kind, Vec3 block) {
        var found = new ArrayList<int[]>();
        double x = block.x() + .5, y = block.y() + .5, z = block.z() + .5;
        boolean door = kind.equals(RoomRoute.DOOR);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                int c = columnAt(x + dx, z + dz);
                if (c < 0) continue;
                for (int node = first[c]; node < first[c + 1]; node++) {
                    var p = position(node);
                    // A door is as wide as three blocks, and one goes through it: no hand has to reach it.
                    if (door) {
                        double off = Math.hypot(p.x() - x, p.z() - z);
                        if (off <= DOOR && Math.abs(p.y() - block.y()) <= DOOR) found.add(new int[] {node, (int) (off * 10)});
                        continue;
                    }
                    double far = Math.sqrt((p.x() - x) * (p.x() - x) + (p.z() - z) * (p.z() - z)
                            + (p.y() + EYE - y) * (p.y() + EYE - y));
                    if (far > REACH || !sees(p.add(0, EYE, 0), x, y, z, far)) continue;
                    // An item has to be walked over, the others only clicked or shot.
                    if (kind.equals("item") && (Math.hypot(p.x() - x, p.z() - z) > ITEM || Math.abs(p.y() + .5 - y) > ITEM)) continue;
                    double left = kind.equals("item") ? Math.hypot(p.x() - x, p.z() - z) * 1.5 + Math.abs(p.y() + .5 - y) : Math.max(0, far - 2.5);
                    found.add(new int[] {node, (int) (left * 10)});
                }
            }
        }
        return found;
    }

    /** The last block before the secret does not count: a place may be one block off. */
    private boolean sees(Vec3 eye, double x, double y, double z, double far) {
        for (double at = .5; at < far - .9; at += .25) {
            double t = at / far, py = eye.y() + (y - eye.y()) * t;
            int i = (int) Math.floor(eye.x() + (x - eye.x()) * t), k = (int) Math.floor(eye.z() + (z - eye.z()) * t);
            int block = ground.at(i, (int) Math.floor(py), k);
            if (block == GroundBlocks.UNKNOWN || block > 0 && (py - Math.floor(py)) * 16 < block) return false;
        }
        return true;
    }

    /** Costs from everywhere to a goal, or from one place to everywhere. */
    final class Flood {
        private final boolean outwards;
        private final int[] far = new int[nodes], step = new int[nodes];
        private long[] heap = new long[256];
        private int waiting;

        Flood(boolean outwards, List<int[]> seeds) {
            this.outwards = outwards;
            Arrays.fill(far, Integer.MAX_VALUE);
            Arrays.fill(step, -1);
            for (int[] seed : seeds) {
                if (seed[1] >= far[seed[0]]) continue;
                far[seed[0]] = seed[1];
                push(seed[1], seed[0]);
            }
        }

        boolean done() { return waiting == 0; }

        /** @return what is left of the budget, in places looked at */
        int run(int budget) {
            while (waiting > 0 && budget > 0) {
                long top = pop();
                int node = (int) top, reached = (int) (top >>> 32);
                if (reached > far[node]) continue;
                budget--;
                for (int link = outwards ? out[node] : in[node]; link >= 0; link = outwards ? nextOut[link] : nextIn[link]) {
                    int other = outwards ? to[link] : from[link], sum = reached + Math.abs(cost[link]);
                    if (sum >= far[other]) continue;
                    far[other] = sum;
                    step[other] = node;
                    push(sum, other);
                }
            }
            return budget;
        }

        private void push(int priority, int node) {
            if (waiting == heap.length) heap = Arrays.copyOf(heap, waiting * 2);
            long value = (long) priority << 32 | node;
            int at = waiting++;
            for (int up; at > 0 && heap[up = at - 1 >> 1] > value; at = up) heap[at] = heap[up];
            heap[at] = value;
        }

        private long pop() {
            long top = heap[0], last = heap[--waiting];
            int at = 0;
            for (int child; (child = 2 * at + 1) < waiting; at = child) {
                if (child + 1 < waiting && heap[child + 1] < heap[child]) child++;
                if (heap[child] >= last) break;
                heap[at] = heap[child];
            }
            heap[at] = last;
            return top;
        }

        boolean reached(int node) { return node >= 0 && far[node] != Integer.MAX_VALUE; }

        /** In blocks, infinite where no way is known. */
        double cost(int node) { return reached(node) ? far[node] / 10.0 : Double.POSITIVE_INFINITY; }

        /** Of the places reached, the one closest to a block. Another floor counts as further away. */
        int closest(Vec3 block) {
            int best = -1;
            double least = Double.MAX_VALUE;
            for (int node = 0; node < far.length; node++) {
                if (far[node] == Integer.MAX_VALUE) continue;
                double x = x0 + column[node] % sx - block.x(), z = z0 + column[node] / sx - block.z();
                double off = Math.hypot(Math.hypot(x, z), 2 * (y0 + height[node] / 16.0 - block.y())) + far[node] / 1000.0;
                if (off >= least) continue;
                least = off;
                best = node;
            }
            return best;
        }

        /** The corners of the way from a place to the goal, at foot height. */
        List<Vec3> way(int node) { return path(node).points(); }

        Path path(int node) {
            var path = new ArrayList<Integer>();
            for (int at = node; at >= 0; at = step[at]) path.add(at);
            var corners = new ArrayList<Vec3>();
            var dug = new ArrayList<List<Vec3>>();
            corners.add(position(node));
            dug.add(List.of());
            for (int at = 0; at < path.size() - 1;) {
                int next = at + 1;
                boolean dig = digs(path.get(at), path.get(next));
                while (!dig && next + 1 < path.size() && next - at < 24 && !digs(path.get(next), path.get(next + 1))
                        && straight(path.get(at), path.get(next + 1))) next++;
                corners.add(position(path.get(next)));
                dug.add(dig ? List.copyOf(blocks(path.get(at), path.get(next))) : List.of());
                at = next;
            }
            return new Path(corners, dug);
        }

        /** Whether the way goes through blocks between two places that follow each other on it. */
        private boolean digs(int a, int b) {
            if (digs == null) return false;
            for (int link = out[a]; link >= 0; link = nextOut[link]) {
                if (to[link] == b && Math.abs(cost[link]) == Math.abs(far[a] - far[b])) return cost[link] < 0;
            }
            return false;
        }
    }

    /** Whether nothing but open ground lies between two places close to each other. */
    boolean joined(Vec3 a, Vec3 b) {
        int from = under(a), to = under(b);
        return from >= 0 && to >= 0 && (from == to || straight(from, to));
    }

    /** Whether a straight line stays on the ground, with room for the shoulders. */
    private boolean straight(int a, int b) {
        Vec3 p = position(a), q = position(b);
        double dx = q.x() - p.x(), dz = q.z() - p.z(), length = Math.hypot(dx, dz);
        if (length == 0) return false;
        double sideX = -dz / length * .3, sideZ = dx / length * .3;
        int parts = (int) Math.ceil(length * 3);
        for (int i = 0; i <= parts; i++) {
            double t = i / (double) parts;
            int line = (int) (height[a] + (height[b] - height[a]) * t);
            for (int k = -1; k <= 1; k++) {
                int c = columnAt(p.x() + dx * t + sideX * k, p.z() + dz * t + sideZ * k);
                if (c < 0) return false;
                int at = highest(c, line + 10);
                if (at < first[c] || line - height[at] > 10 || floats(at)) return false;
            }
        }
        return true;
    }
}
