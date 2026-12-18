package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.Gem.Type.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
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
        var ranked = VeinPicks.pick(all, feet, Set.of(ONYX), Set.of(a.anchor(), c.anchor()), 40, 6);
        assertEquals(List.of(b, a, d, c), ranked);
        assertEquals(List.of(b, d, c), VeinPicks.perGem(ranked));
        assertEquals(List.of(a, c), VeinPicks.pick(all, feet, Set.of(ONYX), Set.of(), 30, 2));
        assertEquals(List.of(c, d, a), VeinPicks.perGem(VeinPicks.pick(all, feet, Set.of(), Set.of(), 50, 6)));
    }

    @Test
    void stableTiesAndEmpty() {
        var left = vein(RUBY, -3);
        var right = vein(ONYX, 3);
        assertEquals(List.of(left, right), VeinPicks.pick(List.of(right, left), feet, Set.of(), Set.of(), 3, 2));
        assertTrue(VeinPicks.pick(List.of(), feet, Set.of(), Set.of(), 20, 3).isEmpty());
    }
}
