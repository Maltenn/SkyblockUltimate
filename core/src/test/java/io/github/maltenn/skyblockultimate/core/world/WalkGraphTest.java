package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class WalkGraphTest {
    private static WalkGraph line(WalkGraph graph, int count) {
        for (int i = 0; i < count; i++) {
            int n = graph.add(i * 3, 70, 0);
            if (n > 0) {
                graph.connect(n - 1, n);
                graph.connect(n, n - 1);
            }
        }
        return graph;
    }

    @Test
    void storedFormKeepsPlacesAndSteps() {
        var graph = new WalkGraph();
        int a = graph.add(-1023.25, 31.5, 900.125), b = graph.add(4, 100, -7), c = graph.add(7, 90, -7);
        graph.connect(a, b);
        graph.connect(b, a);
        graph.connect(b, c);
        var read = WalkGraph.decode(graph.encode());
        assertEquals(3, read.size());
        assertEquals(-1023.25, read.x(a));
        assertEquals(31.5, read.y(a));
        assertEquals(900.125, read.z(a));
        assertTrue(read.linked(a, b) && read.linked(b, a) && read.linked(b, c));
        assertFalse(read.linked(c, b));
        assertEquals(graph.length(), read.length());
        assertEquals(b, read.near(4.5, 100, -7, 2, 1, -1));
        assertArrayEquals(graph.encode(), read.encode());
    }

    @Test
    void damagedContentIsRefused() {
        byte[] good = line(new WalkGraph(), 50).encode();
        var random = new Random(4);
        for (int i = 0; i < 500; i++) {
            byte[] bad = good.clone();
            bad[random.nextInt(bad.length)] ^= (byte) (1 + random.nextInt(255));
            assertNull(WalkGraph.decode(bad));
            assertNull(WalkGraph.decode(java.util.Arrays.copyOf(good, random.nextInt(good.length))));
        }
    }

    @Test
    void theFullestGraphFitsTheFileLimit() {
        var graph = line(new WalkGraph(), WalkGraph.LIMIT);
        for (int n = 0; n < graph.size(); n++) {
            for (int k = 2; k < 12; k++) graph.connect(n, (n + k * 17) % graph.size());
        }
        byte[] bytes = graph.encode();
        assertTrue(bytes.length <= WalkGraph.BYTES && bytes.length < 170_000, "" + bytes.length);
        assertEquals(WalkGraph.LIMIT, WalkGraph.decode(bytes).size());
        assertThrows(IllegalStateException.class, () -> graph.add(0, 0, 0));
    }

    @Test
    void trimmingDropsWhatWasWalkedLongestAgo() {
        var graph = line(new WalkGraph(100), 100);
        for (int n = 0; n < 20; n++) graph.touch(n);
        int last = graph.trim(99);
        assertEquals(89, graph.size());
        assertEquals(297, graph.x(last));
        assertTrue(graph.linked(last, last - 1));
        assertTrue(graph.linked(0, 1));
        assertEquals(19, graph.near(57, 70, 0, 0.5, 1, -1));
        assertEquals(-1, graph.near(66, 70, 0, 0.5, 1, -1), "walked before the others");
        assertEquals(-1, graph.link(19, 1), "its step onwards went with it");
        assertEquals((19 + 68) * 3, graph.length());
        assertArrayEquals(graph.encode(), WalkGraph.decode(graph.encode()).encode());
    }

    @Test
    void aSmallLimitHoldsWhileWalkingOn() {
        var graph = new WalkGraph(60);
        var learner = new WalkLearner(new Footing() {
            @Override public boolean read(Step into) { return false; }
            @Override public boolean walkable(double x, double y, double z, double a, double b, double c) { return false; }
            @Override public boolean blocked(double x, double y, double z, double a, double b, double c) { return false; }
        });
        learner.use(graph);
        var step = new Footing.Step();
        for (int i = 0; i < 6000; i++) {
            step.set(i * 0.28, 70, 0, Footing.Kind.GROUND, i == 0, 0.7);
            learner.step(step);
            assertTrue(graph.size() <= 60);
        }
        int here = learner.at();
        assertTrue(Math.abs(graph.x(here) - step.x) < 4);
        WalkWay way = find(new WalkSearch(), graph, here, step.x - 120, 0);
        assertTrue(way.size() > 30, "the newest stretch is whole");
    }

    @Test
    void searchingAFullIslandIsQuick() {
        var graph = new WalkGraph();
        int side = 77;
        for (int i = 0; i < side * side; i++) {
            graph.add(i % side * 3, 70, i / side * 3);
            if (i % side > 0) both(graph, i, i - 1);
            if (i >= side) both(graph, i, i - side);
        }
        var search = new WalkSearch();
        WalkWay way = find(search, graph, 0, (side - 1) * 3, (side - 1) * 3);
        assertEquals(2 * side - 1, way.size());
        for (int i = 0; i < 300; i++) find(search, graph, i, 200, 200);
        long start = System.nanoTime();
        for (int i = 0; i < 100; i++) find(search, graph, i, 200, 200);
        double each = (System.nanoTime() - start) / 100 / 1e6;
        System.out.println("walked path search, 5929 places: " + each + " ms");
        assertTrue(each < 25, each + " ms");
    }

    private static WalkWay find(WalkSearch search, WalkGraph graph, int start, double x, double z) {
        var feet = new Vec3(graph.x(start), graph.y(start), graph.z(start));
        return search.find(graph, start, true, null, null, feet, x, 70, z);
    }

    private static void both(WalkGraph graph, int a, int b) {
        graph.connect(a, b);
        graph.connect(b, a);
    }
}
