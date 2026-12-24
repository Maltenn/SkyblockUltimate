package io.github.maltenn.skyblockultimate.features.world.fairy;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulData.Pos;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SoulMatcherTest {
    private final Vec3 feet = new Vec3(.5, 70.5, .5);
    private final Pos near = new Pos(1, 70, 0);
    private final Pos side = new Pos(6, 70, 1);
    private final Pos high = new Pos(0, 78, 0);

    @Test void distanceTiersAndPending() {
        var click = new SoulMatcher(feet, true, 50);
        assertTrue(click.resolve(List.of(), Set.of(), 51).isEmpty());
        assertEquals(near, click.resolve(List.of(high, near, side), Set.of(), 5049).orElseThrow());
        assertEquals(high, click.resolve(List.of(high, near, side), Set.of(near), 60).orElseThrow());
        assertEquals(side, click.resolve(List.of(side), Set.of(), 60).orElseThrow());
        assertTrue(click.resolve(List.of(new Pos(11, 70, 0)), Set.of(), 60).isEmpty());
        assertTrue(click.resolve(List.of(near), Set.of(), 5050).isEmpty());
    }

    @Test void duplicateCannotConsumeNeighbour() {
        var click = new SoulMatcher(feet, false, 0);
        assertTrue(click.resolve(List.of(near, side), Set.of(near), 1).isEmpty());
        assertEquals(near, click.resolve(List.of(near, side), Set.of(), 1).orElseThrow());
    }
}
