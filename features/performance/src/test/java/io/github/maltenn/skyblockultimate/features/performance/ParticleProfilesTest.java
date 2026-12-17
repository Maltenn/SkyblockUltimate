package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.BlockBursts;
import io.github.maltenn.skyblockultimate.features.performance.ParticleProfiles.Profile;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ParticleProfilesTest {
    @Test
    void rawModes() {
        for (String id : List.of("hub", "dungeon_hub", "crimson_isle", "dwarven_mines", "mining_3")) {
            assertEquals(Profile.BUSY, Profile.of(id));
        }
        for (String id : List.of("dungeon", "kuudra", "kuudras_hollow")) assertEquals(Profile.COMBAT, Profile.of(id));
        assertEquals(Profile.GARDEN, Profile.of("garden"));
        assertEquals(Profile.OTHER, Profile.of(null));
        assertEquals(Profile.OTHER, Profile.of("unknown"));
    }

    @Test
    void presets() {
        for (Profile profile : Profile.values()) {
            var strong = ParticleProfiles.shares("strong", profile);
            var balanced = ParticleProfiles.shares("balanced", profile);
            for (var category : ParticleCategory.values()) assertTrue(strong.get(category) <= balanced.get(category));
        }
        for (String preset : List.of("balanced", "strong")) {
            var shares = ParticleProfiles.shares(preset, Profile.COMBAT);
            assertEquals(100, shares.get(ParticleCategory.SPELLS));
            assertEquals(100, shares.get(ParticleCategory.DUST));
            var input = new ParticlePlan.Options(preset, Map.of(), 4, 5, "busy", "profile", false, "", true);
            assertEquals(0, ParticlePlan.rules(input, Profile.COMBAT, Set.of(), false).farDistance());
            assertEquals(16, ParticlePlan.rules(input, Profile.BUSY, Set.of(), false).farDistance());
            var garden = ParticlePlan.rules(input, Profile.GARDEN, Set.of(), false);
            assertTrue(garden.percent().get("minecraft:block") < 100);
            assertEquals(preset.equals("strong") ? BlockBursts.ALL : BlockBursts.OTHERS, garden.blockBursts());
        }
    }
}
