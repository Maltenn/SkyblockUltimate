package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MatriarchPilesTest {
    private final MatriarchPiles piles = new MatriarchPiles();
    private final List<HeadStand> heads = new ArrayList<>();
    private final Vec3 feet = new Vec3(0, 0, 0);

    private void stack(int id, double x, double y) {
        for (int i = 0; i < 2; i++) {
            heads.add(new HeadStand(id + i, Optional.of("HEAVY_PEARL"), "skin",
                    new Vec3(x, y + i, 0), OptionalLong.empty()));
        }
    }

    private List<MatriarchPiles.Ending> read(long millis, BodySeen... bodies) {
        return piles.read(heads, Set.of(), List.of(bodies), true, feet, Instant.ofEpochMilli(millis), 8);
    }

    @Test
    void visibleSlimeReplacesFallbackAndDisappearsEvenWithHeadsLeft() {
        stack(1, 0, 0);
        stack(3, 3, 0);
        read(0);
        assertEquals(2, piles.route().size());
        var slime = new BodySeen(8, "minecraft:slime", "", feet, Box.around(feet, 1, 1));
        read(100, slime);
        assertEquals(1, piles.route().size());
        assertEquals("body", piles.next().source());
        assertEquals(slime.box().grow(0.25), piles.next().box());
        assertTrue(read(1200, slime).isEmpty());
        assertTrue(read(1300).isEmpty());
        assertEquals(1, read(2300).size());
        assertNull(piles.next());
        piles.read(heads, Set.of(), List.of(), false, feet, Instant.ofEpochSecond(3), 8);
        assertEquals("stack", piles.next().source());
    }

    @Test
    void textureCanCompleteASingleHead() {
        stack(1, 0, 0);
        heads.removeLast();
        heads.add(new HeadStand(2, Optional.empty(), "abc", new Vec3(0.75, 3, 0), OptionalLong.empty()));
        read(0);
        assertNull(piles.next());
        piles.read(heads, Set.of("abc"), List.of(), true, feet, Instant.EPOCH, 8);
        assertEquals(Box.around(feet.add(0, -0.5, 0), 1.2, 1.4), piles.next().box());
    }

    @Test
    void threeLowestWithDistanceTiesFromPreviousPoint() {
        stack(1, 10, 0);
        stack(3, 0, 3);
        stack(5, 10, 4.5);
        stack(7, 0, 5);
        read(0);
        assertEquals(List.of(1, 5, 3), piles.route().stream().map(MatriarchPiles.Pile::id).toList());
    }

    @Test
    void debounceAndDistance() {
        stack(1, 1, 0);
        stack(3, 10, 0);
        read(0);
        heads.clear();
        assertTrue(read(100).isEmpty());
        stack(1, 1, 0);
        read(600);
        var far = read(1100);
        assertEquals(1, far.size());
        assertFalse(far.getFirst().near());
        heads.clear();
        read(1200);
        assertTrue(read(2199).isEmpty());
        assertTrue(read(2200).getFirst().near());
        assertTrue(read(3200).isEmpty());
    }
}
