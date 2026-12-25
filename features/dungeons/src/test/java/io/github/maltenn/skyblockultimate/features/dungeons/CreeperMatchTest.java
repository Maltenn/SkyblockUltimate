package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.CreeperScan.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CreeperMatchTest {
    static final Vec3 C = new Vec3(.5, .5, .5);

    private static Vec3 p(int x, int z) { return new Vec3(x, 0, z); }

    private CreeperMatch.Result solve(List<Vec3> points, Vec3... dark) {
        var map = new LinkedHashMap<Vec3, Boolean>();
        for (Vec3 v : points) map.put(v, Arrays.asList(dark).contains(v));
        return CreeperMatch.solve(new CreeperRoom(C, true, null, map), C, List.of());
    }

    @Test
    void symmetricRoomAndDecoysAreStableAcrossShuffles() {
        var points = new ArrayList<>(List.of(p(-8,0), p(8,0), p(0,-8), p(0,8),
                p(-7,-7), p(7,7), p(-7,7), p(7,-7), p(10,4), p(4,10)));
        var result = solve(points);
        assertEquals(Set.of(p(10,4), p(4,10)), result.unmatched());
        assertEquals(4, result.beams().size());
        assertTrue(result.beams().stream().allMatch(e -> e.miss() == 0));
        Collections.shuffle(points, new Random(539));
        assertEquals(result, solve(points));
    }

    @Test
    void exactGetsBothWhereSkyblockerGreedyWouldStealTheOnlyPartner() {
        var points = List.of(p(-8,0), p(8,0), p(-8,1), p(8,1));
        var result = solve(points);
        assertEquals(2, result.beams().size());
        assertTrue(result.beams().stream().allMatch(e -> e.miss() > 0));
        var fixed = solve(points, points.getFirst(), points.get(1));
        assertEquals(1, fixed.beams().stream().filter(CreeperMatch.Beam::done).count());
        assertEquals(2, fixed.beams().size());
    }

    @Test
    void rejectsInfiniteLineOnOneSide() {
        assertTrue(solve(List.of(p(2,0), p(10,0))).beams().isEmpty());
    }

    @Test
    @org.junit.jupiter.api.Timeout(3)
    void denseTwentyFourExactThenTentativeGreedy() {
        var points = new ArrayList<Vec3>();
        for (int i = 3; i < 15; i++) {
            points.add(p(i,0));
            points.add(p(-i,0));
        }
        var result = solve(points);
        assertEquals(12, result.beams().size());
        assertFalse(result.tentative());
        points.add(p(15,0));
        assertTrue(solve(points).greedy());
        assertTrue(solve(points).tentative());
    }
}
