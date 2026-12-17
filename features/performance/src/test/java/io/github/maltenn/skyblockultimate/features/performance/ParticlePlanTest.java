package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.BlockBursts;
import io.github.maltenn.skyblockultimate.features.performance.ParticleProfiles.Profile;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ParticlePlanTest {
    @Test
    void customSettingsAndStormCeiling() {
        for (boolean protect : new boolean[]{true, false}) {
            var input = new ParticlePlan.Options("custom", Map.of(ParticleCategory.HITS, 3,
                    ParticleCategory.DUST, 90, ParticleCategory.SPELLS, 100), 4, 32, "everywhere",
                    "keep", true, ", Crit, ,MOD:Spark, ", protect);
            var watching = Set.of("minecraft:note");
            var rules = ParticlePlan.rules(input, Profile.COMBAT, watching, false);
            assertEquals(protect ? Set.of("minecraft:crit", "mod:spark", "minecraft:note")
                    : Set.of("minecraft:crit", "mod:spark"), rules.neverHide());
            assertEquals(32, rules.farDistance());
            assertEquals(90, rules.percent().get("minecraft:dust"));
            assertFalse(rules.percent().containsKey("minecraft:witch"));
            assertTrue(rules.hideCracks());
            var storm = ParticlePlan.rules(input, Profile.BUSY, watching, true);
            assertEquals(3, storm.percent().get("minecraft:crit"));
            assertEquals(30, storm.percent().get("minecraft:dust"));
            assertEquals(40, storm.percent().get("minecraft:witch"));
            assertEquals(BlockBursts.KEEP, ParticlePlan.rules(input, Profile.GARDEN, watching, true).blockBursts());
        }
    }
}
