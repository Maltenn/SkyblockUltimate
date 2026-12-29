package io.github.maltenn.skyblockultimate.core.world;

import static io.github.maltenn.skyblockultimate.core.world.TerrainCodes.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Avoided;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TerrainSearchTest {
    /** Blocks by position; y from 0 to 63. */
    interface Blocks { int at(int x, int y, int z); }

    static final Blocks FLAT = (x, y, z) -> y == 9 ? 16 : 0;

    static TerrainChunk chunk(Blocks blocks, int cx, int cz) {
        byte[][] sections = new byte[4][];
        for (int s = 0; s < 4; s++) {
            sections[s] = new byte[4096];
            for (int i = 0; i < 4096; i++) sections[s][i] = (byte) blocks.at(cx * 16 + (i & 15), s * 16 + (i >> 8), cz * 16 + (i >> 4 & 15));
        }
        return TerrainChunk.of(0, sections);
    }

    static TerrainMap map(Blocks blocks, int chunks) {
        var map = new TerrainMap();
        for (int x = -chunks; x < chunks; x++) for (int z = -chunks; z < chunks; z++) map.put(x, z, chunk(blocks, x, z));
        return map;
    }

    /** Walls and more over flat ground, whose top is at height 10. */
    static Blocks with(Blocks more) {
        return (x, y, z) -> {
            int code = more.at(x, y, z);
            return code == 99 ? 0 : code != 0 ? code : FLAT.at(x, y, z);
        };
    }

    static WalkWay find(Blocks blocks, Vec3 from, Vec3 to) { return find(blocks, from, to, null); }

    static WalkWay find(Blocks blocks, Vec3 from, Vec3 to, WalkAvoid avoid) {
        return new TerrainSearch().find(new TerrainSearch.Task(map(blocks, 4), new WalkGraph(), null, from, to.x(), to.y(), to.z(), avoid, () -> false));
    }

    static double length(WalkWay way) { return TerrainSearch.length(way.points, way.ground); }

    private static final Vec3 HERE = new Vec3(0.5, 10, 0.5);

    @Test
    void openGroundIsOneStraightLine() {
        var way = find(FLAT, HERE, new Vec3(30.5, 10, 17.5));
        assertEquals(Math.hypot(30, 17), length(way), 0.5);
        assertEquals(new Vec3(30.5, 10, 17.5), way.points.getLast());
        assertTrue(way.ground.stream().allMatch(Ground.WALKED::equals));
        for (int i = 1; i < way.size(); i++) assertTrue(way.points.get(i).distanceTo(way.points.get(i - 1)) <= 4.5);
    }

    @Test
    void aWallIsPassedAtItsNearerEnd() {
        Blocks wall = with((x, y, z) -> x == 10 && z > -20 && z < 6 && y < 14 && y > 9 ? SOLID : 0);
        var way = find(wall, HERE, new Vec3(20.5, 10, 0.5));
        double best = Math.hypot(10, 6) * 2;
        assertTrue(length(way) < best + 1.5 && length(way) > best - 1, "" + length(way));
        for (int i = 1; i < way.size(); i++) {
            var a = way.points.get(i - 1);
            var b = way.points.get(i);
            for (double t = 0; t <= 1; t += 0.05) {
                double x = a.x() + (b.x() - a.x()) * t, z = a.z() + (b.z() - a.z()) * t;
                assertFalse(x > 9.7 && x < 11.3 && z < 6.2, x + " " + z);
            }
        }
        assertNull(find(with((x, y, z) -> x == 10 && y < 63 && y > 9 ? SOLID : 0), HERE, new Vec3(20.5, 10, 0.5)));
    }

    @Test
    void whatCanBeClimbedIsClimbed() {
        // A plateau five blocks up from x 10 on, with stairs at z 20 only.
        Blocks plateau = (x, y, z) -> x >= 10 ? y <= 14 ? 16 : 0
                : z >= 20 && z <= 22 && x >= 5 ? y == 9 + x - 4 ? STAIR : y < 9 + x - 4 ? 16 : 0 : y == 9 ? 16 : 0;
        var up = find(plateau, HERE, new Vec3(20.5, 15, 0.5));
        assertTrue(up.points.stream().anyMatch(p -> p.z() > 19.5), up.points.toString());
        // Down it is a jump off the ledge instead.
        var down = find(plateau, new Vec3(20.5, 15, 0.5), HERE);
        assertTrue(length(down) < 27, down.points.toString());
        // One block is hopped up anywhere, a fence is not.
        assertTrue(length(find(with((x, y, z) -> x == 10 && y == 10 ? 16 : 0), HERE, new Vec3(20.5, 10, 0.5))) < 23);
        assertNull(find(with((x, y, z) -> x == 10 && y == 10 ? 24 : 0), HERE, new Vec3(20.5, 10, 0.5)));
        // Neither is a block below a low ceiling.
        assertNull(find(with((x, y, z) -> x == 10 && y == 10 ? 16 : y == 12 ? SOLID : 0), HERE, new Vec3(20.5, 10, 0.5)));
    }

    @Test
    void laddersWaterAndGaps() {
        Blocks tower = (x, y, z) -> x >= 10 ? y <= 24 ? 16 : 0 : x == 9 && z == 3 && y > 9 && y <= 24 ? LADDER : y == 9 ? 16 : 0;
        var climbed = find(tower, HERE, new Vec3(15.5, 25, 0.5));
        assertNotNull(climbed);
        assertTrue(climbed.points.stream().anyMatch(p -> p.x() == 9.5 && p.z() == 3.5 && p.y() > 20), climbed.points.toString());
        // A river three deep: swum where there is no bridge near, and the bridge is taken when it is.
        Blocks river = (x, y, z) -> x >= 8 && x < 20 ? y == 6 ? 16 : y > 6 && y <= 9 ? z == 5 && y == 9 ? 16 : WATER : 0 : y <= 9 && y > 5 ? 16 : 0;
        assertTrue(find(river, HERE, new Vec3(30.5, 10, 0.5)).points.stream().anyMatch(p -> p.z() > 5 && p.x() > 8 && p.x() < 20));
        assertTrue(find(river, new Vec3(0.5, 10, -40.5), new Vec3(30.5, 10, -40.5)).points.stream().allMatch(p -> p.z() < -38));
        // One block wide it is jumped, lava never.
        Blocks ditch = (x, y, z) -> x == 10 ? y == 1 ? 16 : 0 : y <= 9 ? 16 : 0;
        assertTrue(length(find(ditch, HERE, new Vec3(20.5, 10, 0.5))) < 21);
        assertNull(find((x, y, z) -> x == 10 && y == 9 ? HARM : y <= 9 ? 16 : 0, HERE, new Vec3(20.5, 10, 0.5)));
    }

    @Test
    void placesToAvoidAreAvoided() {
        var avoid = new WalkAvoid(List.of(new Avoided(new Vec3(10.5, 10, 0.5), 5)));
        var way = find(FLAT, HERE, new Vec3(20.5, 10, 0.5), avoid);
        for (int i = 1; i < way.size(); i++) assertTrue(avoid.open(way.points.get(i - 1), way.points.get(i)));
        assertTrue(length(way) < 26, "" + length(way));
    }

    /** Known ways lead over ground that was never seen, and seen ground cuts their corners. */
    @Test
    void knownWaysFillWhatWasNotSeen() {
        var map = new TerrainMap();
        for (int z = -2; z < 2; z++) {
            map.put(-1, z, chunk(FLAT, -1, z));
            map.put(0, z, chunk(FLAT, 0, z));
            map.put(4, z, chunk(FLAT, 4, z));
            map.put(5, z, chunk(FLAT, 5, z));
        }
        var graph = new WalkGraph();
        int last = -1;
        double[][] walked = {{0.5, 0.5}, {0.5, 14.5}, {14.5, 14.5}, {20.5, 10.5}, {40.5, 5.5}, {60.5, 0.5}, {70.5, 0.5}};
        for (double[] at : walked) {
            int n = graph.add(at[0], 10, at[1]);
            if (last >= 0) {
                graph.connect(last, n);
                graph.connect(n, last);
            }
            last = n;
        }
        var way = new TerrainSearch().find(new TerrainSearch.Task(map, graph, null, HERE, 90.5, 10, 0.5, null, () -> false));
        assertNotNull(way);
        assertTrue(length(way) < 99, length(way) + " " + way.points);
        assertTrue(way.points.contains(new Vec3(40.5, 10, 5.5)));
    }

    @Test
    void whatIsSavedComesBack() {
        var random = new Random(3);
        int[][] height = new int[128][128];
        for (int[] row : height) for (int i = 0; i < 128; i++) row[i] = 5 + random.nextInt(30);
        Blocks rough = (x, y, z) -> y == 50 && (x & 3) == 0 ? LADDER : y <= height[x + 64][z + 64] ? 1 + (x * 7 + z & 15) : 0;
        var map = map(rough, 4);
        byte[] bytes = map.encode();
        var back = TerrainMap.decode(bytes);
        assertEquals(map.size(), back.size());
        for (int x = -4; x < 4; x++) for (int z = -4; z < 4; z++) assertTrue(map.chunk(x, z).same(back.chunk(x, z)));
        bytes[bytes.length / 2] ^= 5;
        assertNull(TerrainMap.decode(bytes));
        assertNull(TerrainMap.decode(java.util.Arrays.copyOf(bytes, 40)));
        assertNull(TerrainMap.decode(new byte[0]));
    }

    @Test
    void severalPlacesAreMeasuredAtOnce() {
        Blocks walls = with((x, y, z) -> y > 9 && y < 14 && (x == 10 && z > -20 && z < 6 || z == -30 && x > -40) ? SOLID : 0);
        var map = map(walls, 4);
        var places = List.of(new Vec3(20.5, 10, .5), new Vec3(-25.5, 10, .5), new Vec3(5.5, 10, -40.5), new Vec3(300, 10, 0), HERE);
        var search = new TerrainSearch();
        var lengths = search.lengths(new TerrainSearch.Task(map, new WalkGraph(), null, HERE, 0, 0, 0, null, () -> false), places,
                Double.POSITIVE_INFINITY);
        for (int i = 0; i < 3; i++) {
            double one = length(find(walls, HERE, places.get(i)));
            assertEquals(one, lengths[i], .08 * one + 1, "place " + i);
        }
        assertEquals(Double.POSITIVE_INFINITY, lengths[3], "never seen");
        assertEquals(0, lengths[4], 1);
        var near = search.lengths(new TerrainSearch.Task(map, new WalkGraph(), null, HERE, 0, 0, 0, null, () -> false), places, 40);
        assertEquals(lengths[0], near[0]);
        assertEquals(Double.POSITIVE_INFINITY, near[2], "further than asked");
        // The next ordinary search is not disturbed.
        assertEquals(25, length(search.find(new TerrainSearch.Task(map, new WalkGraph(), null, HERE, -24.5, 10, .5, null, () -> false))), 1);
    }
}
