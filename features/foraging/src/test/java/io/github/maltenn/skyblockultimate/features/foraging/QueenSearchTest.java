package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class QueenSearchTest {
    private final QueenSearch search = new QueenSearch();

    private Mob queen(int x) {
        return new Mob(x, "Queen Ant", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.empty(), false, List.of(), new Vec3(x, 64, 0), Optional.empty());
    }

    @Test
    void closestNewQueenWithinRadius() {
        search.start(new Vec3(0, 64, 0), Set.of(1), 100);
        assertEquals(queen(3), search.pick(List.of(queen(7), queen(1), queen(3), queen(5)),
                200, 10, 3000).orElseThrow());
        assertTrue(search.pick(List.of(queen(1), queen(11)), 200, 10, 3000).isEmpty());
    }

    @Test
    void bothLimitsInclusive() {
        search.start(new Vec3(0, 64, 0), Set.of(), 100);
        assertFalse(search.expired(3100, 3000));
        assertEquals(queen(10), search.pick(List.of(queen(10)), 3100, 10, 3000).orElseThrow());
        assertTrue(search.expired(3101, 3000));
        assertTrue(search.pick(List.of(queen(2)), 3101, 10, 3000).isEmpty());
    }
}
