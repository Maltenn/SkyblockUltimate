package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class SulphurSpotsTest {
    private final SulphurSpots spots = new SulphurSpots();
    private static final Vec3 ZERO = new Vec3(0, 0, 0);

    private static SightedBlock ore(Vec3 corner) {
        return new SightedBlock("minecraft:sponge", corner, "minecraft:air", OptionalInt.empty());
    }

    @Test
    void wholeBlocksOnEveryAxisAndDiagonal() {
        for (var b : List.of(ZERO, new Vec3(-20, -30, -40))) {
            for (double d : List.of(-5., -4., 4., 5.)) {
                double offset = d + .5;
                for (var feet : List.of(b.add(offset, 0, 0), b.add(0, offset, 0), b.add(0, 0, offset)))
                    assertEquals(Math.abs(d) == 4 ? 0 : .5, SulphurSpots.gap(b, feet));
            }
            assertEquals(0, SulphurSpots.gap(b, b.add(-4, 5, 5)));
            assertEquals(Math.sqrt(3), SulphurSpots.gap(b, b.add(-5, 6, 6)));
        }
    }

    @Test
    void edgeAndMemory() {
        spots.observe(List.of(ore(ZERO)));
        assertTrue(spots.choose(ZERO).inside());
        assertTrue(spots.choose(new Vec3(5.25, 0, 0)).inside());
        assertFalse(spots.choose(new Vec3(5.26, 0, 0)).inside());
        assertFalse(spots.choose(new Vec3(5.1, 0, 0)).inside());
        assertNotNull(spots.choose(new Vec3(32, 0, 0)));
        assertNull(spots.choose(new Vec3(32.01, 0, 0)));
        assertTrue(spots.choose(ZERO).inside());
    }

    @Test
    void tieThenOneBlockAdvantageAndRemovalNeverInfersNeighbours() {
        Vec3 left = new Vec3(-6, 0, 0), right = new Vec3(5, 0, 0);
        spots.observe(List.of(ore(right), ore(left)));
        assertEquals(left, spots.choose(ZERO).corner());
        assertEquals(left, spots.choose(new Vec3(.49, 0, 0)).corner());
        assertEquals(right, spots.choose(new Vec3(.5, 0, 0)).corner());
        spots.forget(right);
        assertEquals(left, spots.choose(ZERO).corner());
        spots.forget(left);
        spots.observe(List.of(new SightedBlock("minecraft:sulfur", ZERO, "minecraft:air", OptionalInt.empty())));
        assertNull(spots.choose(ZERO));
    }

    @Test
    void minedOreStaysOutUntilItIsSightedAnew() {
        spots.observe(List.of(ore(ZERO)));
        spots.forget(ZERO);
        spots.observe(List.of(ore(ZERO)));
        assertNull(spots.choose(ZERO));
        spots.observe(List.of());
        spots.observe(List.of(ore(ZERO)));
        assertTrue(spots.choose(ZERO).inside());
        spots.forget(ZERO);
        spots.grown(ZERO);
        spots.observe(List.of(ore(ZERO)));
        assertTrue(spots.choose(ZERO).inside());
    }
}
