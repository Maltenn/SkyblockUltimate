package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.RoomBlocks.WALL;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Made-up rooms by the hundred. The ways found in them are held against a search that knows nothing of the walker: a plain
 * one over the blocks with four directions, and a body that is pushed along every line that would be drawn.
 */
class RoomWalkFuzzTest {
    static final int TOP = 90, LOW = 50;

    /** Walls with gaps, pillars, platforms with stairs, pits, low ceilings, slabs, carpets, fences, and with wet also pools, lava and ladders. */
    static void scatter(Random r, RoomBlocks room, int size, boolean wet) {
        for (int i = 0; i < size / 4; i++) {
            int x = 2 + r.nextInt(size - 10), z = 2 + r.nextInt(size - 10), w = r.nextInt(7), d = r.nextInt(7);
            switch (r.nextInt(wet ? 10 : 8)) {
                case 0 -> {
                    boolean along = r.nextBoolean();
                    int at = 2 + r.nextInt(size - 4), high = 71 + r.nextInt(18);
                    if (along) room.fill(1, 70, at, size - 1, high, at, WALL);
                    else room.fill(at, 70, 1, at, high, size - 1, WALL);
                    for (int gap = r.nextInt(3); gap > 0; gap--) {
                        int from = 1 + r.nextInt(size - 4), to = from + r.nextInt(3), up = 70 + r.nextInt(4);
                        if (along) room.fill(from, 70, at, to, up, at, 0);
                        else room.fill(at, 70, from, at, up, to, 0);
                    }
                }
                case 1 -> room.fill(x, 70, z, x, 70 + r.nextInt(6), z, WALL);
                case 2 -> {
                    int y = 71 + r.nextInt(8);
                    room.fill(x + 8, y, z, x + 8 + w, y, z + d, WALL);
                    // Sometimes stairs lead up, of whole blocks or with slabs between.
                    int kind = r.nextInt(3);
                    for (int k = 0; kind > 0 && y - 1 - k >= 70 && x + 7 - k > 0; k++) {
                        room.fill(x + 7 - k, 70, z, x + 7 - k, y - 1 - k, z, WALL);
                        if (kind == 2 && k % 2 == 0) room.fill(x + 7 - k, y - k, z, x + 7 - k, y - k, z, 8);
                    }
                }
                case 3 -> {
                    int deep = 1 + r.nextInt(6);
                    room.fill(x, 70 - deep, z, x + w / 2, 69, z + d, 0).fill(x, 69 - deep, z, x + w / 2, 69 - deep, z + d, WALL);
                }
                case 4 -> room.fill(x, 72 + r.nextInt(2), z, x + w, 72 + r.nextInt(2), z + d, WALL);
                case 5 -> {
                    for (int k = 0; k < 6; k++) {
                        int px = 1 + r.nextInt(size - 2), pz = 1 + r.nextInt(size - 2);
                        room.fill(px, 70, pz, px, 70, pz, new int[] {8, 1, 24, 14}[r.nextInt(4)]);
                    }
                }
                case 6 -> room.fill(x, 70, z, r.nextBoolean() ? x + w : x, 70, z + d, 24);
                case 7 -> room.fill(x, 70, z, x + w, 70, z + d, 8).fill(x + 1, 70, z + 1, x + w - 1, 70, z + d - 1, 16);
                case 8 -> {
                    int deep = 1 + r.nextInt(4);
                    room.fill(x, 69 - deep, z, x + w, 69 - deep, z + d, WALL)
                            .fill(x, 70 - deep, z, x + w, 69, z + d, r.nextInt(3) == 0 ? GroundBlocks.LAVA : GroundBlocks.WATER);
                }
                default -> {
                    int high = 72 + r.nextInt(8);
                    room.fill(x + 1, 70, z, x + 1 + w, high, z + d, WALL).fill(x, 70, z, x, high, z, GroundBlocks.LADDER);
                }
            }
        }
    }

    static GroundBlocks.Ground ground(RoomBlocks room, Set<Integer> cells) {
        var corners = RoomFrame.corners(cells, TOP);
        var ground = room.reader.read(low(corners), high(corners));
        for (int i = 0; i < 2000 && !ground.ready(); i++) room.reader.tick();
        assertTrue(ground.ready());
        return ground;
    }

    private static Vec3 low(List<Vec3> corners) { return new Vec3(corners.getFirst().x(), LOW, corners.getFirst().z()); }
    private static Vec3 high(List<Vec3> corners) { return new Vec3(corners.get(2).x(), TOP - 1, corners.get(2).z()); }

    private static RoomWalk walk(GroundBlocks.Ground ground, Set<Integer> cells, Random budget) {
        var corners = RoomFrame.corners(cells, TOP);
        var walk = new RoomWalk(ground, low(corners), high(corners), cells);
        while (!walk.built()) walk.build(budget == null ? 1 << 30 : 1 + budget.nextInt(900));
        return walk;
    }

    private static RoomWalk.Flood flood(RoomWalk walk, boolean outwards, int node, Random budget) {
        var flood = walk.new Flood(outwards, List.of(new int[] {node, 0}));
        while (!flood.done()) flood.run(1 + budget.nextInt(300));
        return flood;
    }

    // What follows knows the blocks only.

    /** Whether something fills part of a column between two heights in sixteenths. Lava and what is not known fill it too. */
    private static boolean filled(GroundBlocks.Ground ground, int x, int z, int low, int high) {
        for (int y = Math.floorDiv(low, 16) - 1; y * 16 < high; y++) {
            int block = ground.at(x, y, z);
            if (block == GroundBlocks.LAVA || block == GroundBlocks.UNKNOWN && y * 16 + 16 > low) return true;
            if (block > 0 && y * 16 + block > low) return true;
        }
        return false;
    }

    /** Tops of blocks with room for a body, in sixteenths. */
    private static List<Integer> tops(GroundBlocks.Ground ground, int x, int z, Set<Integer> cells) {
        var tops = new ArrayList<Integer>();
        if (!RoomWalk.belongs(x, z, cells)) return tops;
        for (int y = LOW; y < TOP; y++) {
            int block = ground.at(x, y, z);
            if (block > 0 && !filled(ground, x, z, y * 16 + block, y * 16 + block + 29)) tops.add(y * 16 + block);
        }
        return tops;
    }

    private record Place(int x, int z, int top) {}

    /** Tenths of a block from one place to every other, in four directions, without leaps, ladders and swimming. */
    private static Map<Place, Integer> plain(GroundBlocks.Ground ground, Set<Integer> cells, Place start) {
        var far = new HashMap<Place, Integer>();
        var open = new PriorityQueue<Map.Entry<Place, Integer>>(Map.Entry.comparingByValue());
        far.put(start, 0);
        open.add(Map.entry(start, 0));
        while (!open.isEmpty()) {
            var next = open.poll();
            Place at = next.getKey();
            if (next.getValue() > far.get(at)) continue;
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                for (int top : tops(ground, at.x + d[0], at.z + d[1], cells)) {
                    int rise = top - at.top;
                    if (rise > 20 || (rise > 0 ? filled(ground, at.x, at.z, top, top + 29)
                            : filled(ground, at.x + d[0], at.z + d[1], top, at.top + 29))) continue;
                    int cost = next.getValue() + 10 + (rise > 9 ? 5 : rise < 0 ? -rise / 16 : 0);
                    var there = new Place(at.x + d[0], at.z + d[1], top);
                    if (cost >= far.getOrDefault(there, Integer.MAX_VALUE)) continue;
                    far.put(there, cost);
                    open.add(Map.entry(there, cost));
                }
            }
        }
        return far;
    }

    private static boolean solid(GroundBlocks.Ground ground, double x, double y, double z) {
        return filled(ground, (int) Math.floor(x), (int) Math.floor(z), (int) Math.floor(y * 16), (int) Math.floor(y * 16) + 1);
    }

    /**
     * Whether a body can follow a stretch that is drawn: along it on the ground, or level at its upper end for a jump, a leap
     * or a drop.
     */
    static boolean passable(GroundBlocks.Ground ground, Vec3 a, Vec3 b) {
        boolean along = true, level = true;
        double length = a.distanceTo(b), upper = Math.max(a.y(), b.y());
        int parts = Math.max(1, (int) Math.ceil(length / .05));
        for (int i = 0; i <= parts; i++) {
            double t = i / (double) parts, x = a.x() + (b.x() - a.x()) * t, z = a.z() + (b.z() - a.z()) * t;
            double y = a.y() + (b.y() - a.y()) * t;
            for (double up : new double[] {.7, .9, 1.1}) along &= !solid(ground, x, y + up, z);
            for (double up : new double[] {.1, .6, 1.1, 1.7}) level &= !solid(ground, x, upper + up, z);
        }
        return along || level;
    }

    @Test void foundWaysHoldAgainstAPlainSearchAndABody() {
        int ways = 0, none = 0;
        var single = new RoomBlocks(Set.of(0), TOP);
        var bent = new RoomBlocks(Set.of(0, 1, 6), TOP);
        for (int seed = 0; seed < 120; seed++) {
            var r = new Random(seed);
            boolean big = seed % 6 == 5, wet = seed % 2 == 1;
            var cells = big ? Set.of(0, 1, 6) : Set.of(0);
            var room = (big ? bent : single).empty();
            scatter(r, room, big ? 62 : 30, wet);
            var ground = ground(room, cells);
            var walk = walk(ground, cells, r);
            assertEquals(walk(ground, cells, null).size(), walk.size(), "built in parts");
            assertTrue(walk.size() > 300, "seed " + seed);
            for (int pair = 0; pair < 8; pair++) {
                int from = r.nextInt(walk.size()), to = r.nextInt(walk.size());
                var out = flood(walk, true, from, r);
                var in = flood(walk, false, to, r);
                String what = "seed " + seed + " from " + walk.position(from) + " to " + walk.position(to);
                assertEquals(out.cost(to), in.cost(from), 1e-9, what);
                Vec3 a = walk.position(from), b = walk.position(to);
                var start = new Place((int) Math.floor(a.x()), (int) Math.floor(a.z()), (int) Math.round(a.y() * 16));
                var end = new Place((int) Math.floor(b.x()), (int) Math.floor(b.z()), (int) Math.round(b.y() * 16));
                var plain = plain(ground, cells, start);
                if (plain.containsKey(start) && plain.containsKey(end) && tops(ground, start.x, start.z, cells).contains(start.top)) {
                    assertTrue(in.reached(from), "a plain search gets there: " + what);
                    if (!wet) assertTrue(in.cost(from) <= plain.get(end) / 10.0 + 1e-9, in.cost(from) + " > " + plain.get(end) + " " + what);
                }
                if (!in.reached(from)) {
                    none++;
                    continue;
                }
                ways++;
                var way = in.way(from);
                assertEquals(a, way.getFirst(), what);
                assertEquals(b, way.getLast(), what);
                double flat = 0;
                for (int i = 1; i < way.size(); i++) {
                    Vec3 p = way.get(i - 1), q = way.get(i);
                    assertTrue(passable(ground, p, q), "through blocks between " + p + " and " + q + ", " + what);
                    flat += Math.hypot(q.x() - p.x(), q.z() - p.z());
                }
                assertTrue(flat <= in.cost(from) * 1.02 + .01, flat + " drawn for " + in.cost(from) + ", " + what);
            }
            ground.close();
        }
        assertTrue(ways > 300 && none > 50, ways + " ways, " + none + " without");
    }

    /** The same blocks turned by a quarter give the same ways: nothing depends on the direction. */
    @Test void aTurnedRoomCostsTheSame() {
        var room = new RoomBlocks(Set.of(0), TOP);
        var turned = new RoomBlocks(Set.of(0), TOP);
        for (int seed = 0; seed < 12; seed++) {
            scatter(new Random(seed), room.empty(), 30, true);
            var ground = ground(room, Set.of(0));
            turned.empty();
            for (int x = 1; x < 30; x++) for (int z = 1; z < 30; z++) for (int y = LOW; y < TOP; y++)
                turned.fill(30 - z, y, x, 30 - z, y, x, ground.at(x - 200, y, z - 200));
            var other = ground(turned, Set.of(0));
            var walk = walk(ground, Set.of(0), null);
            var same = walk(other, Set.of(0), null);
            assertEquals(walk.size(), same.size());
            var r = new Random(seed);
            for (int pair = 0; pair < 6; pair++) {
                Vec3 a = walk.position(r.nextInt(walk.size())), b = walk.position(r.nextInt(walk.size()));
                var in = flood(walk, false, walk.under(b), r);
                var there = flood(same, false, same.under(turn(b)), r);
                assertEquals(in.cost(walk.under(a)), there.cost(same.under(turn(a))), 1e-9, "seed " + seed + " " + a + " " + b);
            }
            ground.close();
            other.close();
        }
    }

    private static Vec3 turn(Vec3 p) { return new Vec3(-200 + 31 - (p.z() + 200), p.y(), -200 + p.x() + 200); }
}
