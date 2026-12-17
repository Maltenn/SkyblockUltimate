package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderLimitRegistryParticlesTest {
    private static Limits limits(ParticleRules rules) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, rules);
    }

    @Test
    void mergeIndependentRules() {
        var a = limits(new ParticleRules(Map.of("crit", 25, "poof", 10), Set.of("note"), 4, 0, BlockBursts.ALL, false));
        var b = limits(new ParticleRules(Map.of("crit", 50, "dust", 0), Set.of("crit"), 2, 32, BlockBursts.OTHERS, true));
        assertEquals(a, RenderLimitRegistry.strictest(a, Limits.NONE));
        assertEquals(b, RenderLimitRegistry.strictest(Limits.NONE, b));
        var merged = RenderLimitRegistry.strictest(a, b);
        assertEquals(merged, RenderLimitRegistry.strictest(b, a));
        assertEquals(new ParticleRules(Map.of("crit", 25, "poof", 10, "dust", 0), Set.of("note", "crit"),
                2, 32, BlockBursts.ALL, true), merged.particles());
        var c = limits(new ParticleRules(Map.of(), Set.of(), 0, 16, BlockBursts.KEEP, false));
        assertEquals(16, RenderLimitRegistry.strictest(merged, c).particles().farDistance());
        var legacy = new Limits(false, 15, 0, List.of(), 0, 0, false, Set.of("minecraft:crit"), 50);
        var both = RenderLimitRegistry.strictest(legacy, merged);
        assertEquals(50, both.particlePercent());
        assertEquals(15, both.nameTagDistance());
        assertTrue(RenderPlan.drawParticle("minecraft:crit", 50, both, .9));
    }

    @Test
    void validatesAndFreezes() {
        var rules = new ParticleRules(Map.of("Crit", 50), Set.of("HEART", "Mod:Spark"), 0, 0, BlockBursts.KEEP, false);
        assertEquals(Map.of("minecraft:crit", 50), rules.percent());
        assertEquals(Set.of("minecraft:heart", "mod:spark"), rules.neverHide());
        assertThrows(UnsupportedOperationException.class, rules.percent()::clear);
        assertThrows(UnsupportedOperationException.class, rules.neverHide()::clear);
        for (int p : List.of(-1, 101)) {
            assertThrows(IllegalArgumentException.class,
                    () -> new ParticleRules(Map.of("crit", p), Set.of(), 0, 0, BlockBursts.KEEP, false));
        }
        for (double d : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new ParticleRules(Map.of(), Set.of(), d, 0, BlockBursts.KEEP, false));
            assertThrows(IllegalArgumentException.class,
                    () -> new ParticleRules(Map.of(), Set.of(), 0, d, BlockBursts.KEEP, false));
        }
        assertThrows(IllegalArgumentException.class, () -> new ParticleRules(Map.of(), Set.of(), 0, 0, null, false));
    }
}
