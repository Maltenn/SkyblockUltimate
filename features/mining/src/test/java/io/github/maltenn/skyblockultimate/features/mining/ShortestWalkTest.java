package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ShortestWalkTest {
    private static final Vec3 HERE = new Vec3(0, 100, 0), A = new Vec3(20, 100, 0), B = new Vec3(0, 100, 30), C = new Vec3(-40, 100, 0);
    private final Map<Vec3, Double> lengths = new HashMap<>();
    private List<Double> last = List.of();
    private int asked;
    private final ShortestWalk walk = new ShortestWalk((WalkedPaths) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[] {WalkedPaths.class}, (proxy, method, args) -> (WalkedPaths.Walks) this::answer));

    /** The same list until something changes, as the service does. */
    private List<Double> answer(Vec3 feet, List<Vec3> places) {
        asked++;
        var next = places.stream().map(p -> lengths.getOrDefault(p, Double.POSITIVE_INFINITY)).toList();
        return next.equals(last) ? last : (last = next);
    }

    private List<Vec3> pick(Vec3 goal) { return walk.of("ore", List.of(A, B, C), p -> p, HERE, goal); }

    @Test
    void withoutAWayTheStraightLineDecides() {
        assertEquals(List.of(A, B, C), pick(null));
        assertFalse(walk.news(HERE));
        lengths.put(C, 50.0);
        assertEquals(List.of(C), pick(null), "the only one with a way");
    }

    @Test
    void betterLengthsThatComeLaterAreNews() {
        lengths.putAll(Map.of(A, 25.0, B, 40.0));
        assertEquals(List.of(A), pick(null));
        assertFalse(walk.news(HERE));
        lengths.put(A, 45.0);
        assertFalse(walk.news(HERE), "not enough to turn round for");
        lengths.put(A, 90.0);
        assertTrue(walk.news(HERE));
        assertEquals(List.of(B), pick(A));
        lengths.put(A, 35.0);
        assertFalse(walk.news(HERE));
        assertEquals(List.of(B), pick(B), "stays");
    }

    @Test
    void aChoiceNobodyMakesAnyMoreAsksForNothing() {
        lengths.putAll(Map.of(A, 25.0, B, 40.0));
        pick(null);
        walk.begin();
        walk.end();
        int before = asked;
        assertFalse(walk.news(HERE));
        assertEquals(before, asked);
        assertEquals(List.of(A), walk.of("ore", List.of(A, B), p -> p, new Vec3(15, 100, 0), null), "right there");
        assertEquals(before, asked);
    }
}
