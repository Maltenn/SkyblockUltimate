package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SoundQuietRegistryTest {
    private static final String FLAP = "minecraft:entity.phantom.flap";
    private static final String CRY = "minecraft:entity.phantom.ambient";
    private final SoundQuietRegistry registry = new SoundQuietRegistry();

    @Test
    void exactNormalisedIdsAndDistinctCounts() {
        registry.add(Map.of("ENTITY.PHANTOM.FLAP", 0));
        assertFalse(registry.allow(FLAP, 0));
        assertFalse(registry.allow(FLAP, 9000));
        assertTrue(registry.allow(FLAP + "_extra", 0));
        assertTrue(registry.allow("mod:entity.phantom.flap", 0));
        assertEquals(2, registry.stopped(Set.of(FLAP, "entity.phantom.flap")));
        assertEquals(2, registry.stopped(Set.of("ENTITY.PHANTOM.FLAP")));
    }

    @Test
    void aLevelForOnePitchLeavesTheOthers() {
        var level = registry.add(new Sounds.Level(Set.of(FLAP), OptionalDouble.empty(), OptionalDouble.of(1.49), 0));
        assertEquals(0, registry.gain(FLAP, 1, 1.4920635f));
        assertEquals(1, registry.gain(FLAP, 1, 1.508f));
        assertEquals(1, registry.gain(FLAP, 1));
        assertEquals(1, registry.gain(CRY, 1, 1.49f));
        level.close();
        assertEquals(1, registry.gain(FLAP, 1, 1.49f));
    }

    @Test
    void rejectsInvalidRules() {
        assertThrows(IllegalArgumentException.class, () -> registry.add(Map.of(" ", 0)));
        assertThrows(IllegalArgumentException.class, () -> registry.add(Map.of(FLAP, -1)));
        assertThrows(IllegalArgumentException.class, () -> registry.add(Map.of(FLAP, 600_001)));
    }

    @Test
    void strictestWinsWithIndependentClocksAndIdempotentClose() {
        var first = registry.add(Map.of(FLAP, 2000, CRY, 4000));
        var second = registry.add(Map.of(FLAP, 4000, CRY, 0));
        assertTrue(registry.allow(FLAP, 0));
        assertFalse(registry.allow(CRY, 0));
        assertFalse(registry.allow(FLAP, 3999));
        assertTrue(registry.allow(FLAP, 4000));
        second.close();
        second.close();
        assertTrue(registry.allow(CRY, 4000));
        assertFalse(registry.allow(FLAP, 5999));
        assertTrue(registry.allow(FLAP, 6000));
        assertFalse(registry.allow(CRY, 6000));
        first.close();
        assertTrue(registry.allow(FLAP, 6000));
        assertEquals(4, registry.stopped(Set.of(FLAP, CRY)));
    }
}
