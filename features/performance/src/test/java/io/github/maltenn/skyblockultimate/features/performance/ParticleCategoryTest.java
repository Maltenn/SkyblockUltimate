package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ParticleCategoryTest {
    @Test
    void partitionOfRegistrySelection() {
        var actual = new HashSet<String>();
        for (var category : ParticleCategory.values()) {
            for (String type : category.ids) {
                assertTrue(type.startsWith("minecraft:"), type);
                assertTrue(actual.add(type.substring(10)), type);
            }
        }
        assertEquals(Set.of("""
                angry_villager ash block block_crumble campfire_cosy_smoke campfire_signal_smoke cherry_leaves
                cloud copper_fire_flame crimson_spore crit damage_indicator dragon_breath dripping_dripstone_lava
                dripping_dripstone_water dripping_honey dripping_lava dripping_obsidian_tear dripping_water
                dust dust_color_transition dust_pillar dust_plume effect enchant enchanted_hit end_rod entity_effect
                explosion explosion_emitter falling_dust falling_spore_blossom firefly flame flash happy_villager
                heart instant_effect item large_smoke lava mycelium note orange_poplar_leaves pale_oak_leaves
                poof portal rain red_poplar_leaves reverse_portal small_flame smoke snowflake soul_fire_flame
                spore_blossom_air sweep_attack tinted_leaves warped_spore white_ash white_smoke witch yellow_poplar_leaves
                """.strip().split("\\s+")), actual);
    }
}
