package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.Gem.Type.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VeinPicksTest {
    private final Vec3 feet = new Vec3(0, 0, 0);

    private GemVein vein(Gem.Type gem, int x) {
        return new GemVein(gem, x, 0, 0, x, 0, 0, feet.add(x, 0, 0), 1);
    }

    @Test
    void priorityThenRecentThenDistance() {
        var a = vein(ONYX, 20);
        var b = vein(ONYX, 40);
        var c = vein(RUBY, 3);
        var d = vein(JADE, 5);
        var all = List.of(c, b, d, a);
        var ranked = VeinPicks.pick(all, feet, null, Set.of(ONYX), Map.of(a.anchor(), 5L, c.anchor(), 5L), 40, 6);
        assertEquals(List.of(b, a, d, c), ranked);
        assertEquals(List.of(b, d, c), VeinPicks.perGem(ranked));
        assertEquals(List.of(a, c), VeinPicks.pick(all, feet, null, Set.of(ONYX), Map.of(), 30, 2));
        assertEquals(List.of(c, d, a), VeinPicks.perGem(VeinPicks.pick(all, feet, null, Set.of(), Map.of(), 50, 6)));
    }

    @Test
    void theChosenGemComesBeforeACommission() {
        var far = vein(JADE, 40);
        var near = vein(ONYX, 5);
        assertEquals(List.of(far, near), VeinPicks.pick(List.of(near, far), feet, JADE, Set.of(JADE, ONYX),
                Map.of(), 100, 6));
    }

    @Test
    void theVeinMinedLongestAgoComesBackFirst() {
        var a = vein(ONYX, 20);
        var b = vein(ONYX, 40);
        var c = vein(ONYX, 60);
        assertEquals(List.of(c, b, a), VeinPicks.pick(List.of(a, b, c), feet, null, Set.of(ONYX),
                Map.of(a.anchor(), 3L, b.anchor(), 30L), 100, 6));
    }

    @Test
    void stableTiesAndEmpty() {
        var left = vein(RUBY, -3);
        var right = vein(ONYX, 3);
        assertEquals(List.of(left, right), VeinPicks.pick(List.of(right, left), feet, null, Set.of(), Map.of(), 3, 2));
        assertTrue(VeinPicks.pick(List.of(), feet, null, Set.of(), Map.of(), 20, 3).isEmpty());
    }
}
