package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LegacyMaterialsTest {
    @Test
    void durabilityPicksTheVariant() {
        assertEquals("minecraft:player_head", LegacyMaterials.modernId("SKULL_ITEM", 3));
        assertEquals("minecraft:lapis_lazuli", LegacyMaterials.modernId("INK_SACK", 4));
        assertEquals("minecraft:bone_meal", LegacyMaterials.modernId("INK_SACK", 15));
        assertEquals("minecraft:light_blue_wool", LegacyMaterials.modernId("WOOL", 3));
        assertEquals("minecraft:black_stained_glass_pane", LegacyMaterials.modernId("STAINED_GLASS_PANE", 15));
        assertEquals("minecraft:white_banner", LegacyMaterials.modernId("BANNER", 15));
        assertEquals("minecraft:dark_oak_log", LegacyMaterials.modernId("LOG_2", 1));
        assertEquals("minecraft:enchanted_golden_apple", LegacyMaterials.modernId("GOLDEN_APPLE", 1));
        assertEquals("minecraft:pufferfish", LegacyMaterials.modernId("RAW_FISH", 3));
    }

    @Test
    void unknownDurabilityFallsBackToTheFirstVariant() {
        assertEquals("minecraft:skeleton_skull", LegacyMaterials.modernId("SKULL_ITEM", 99));
    }

    @Test
    void renamesAndUnchangedNames() {
        assertEquals("minecraft:golden_shovel", LegacyMaterials.modernId("GOLD_SPADE", 0));
        assertEquals("minecraft:wooden_sword", LegacyMaterials.modernId("WOOD_SWORD", 0));
        assertEquals("minecraft:clock", LegacyMaterials.modernId("WATCH", 0));
        assertEquals("minecraft:gunpowder", LegacyMaterials.modernId("SULPHUR", 0));
        assertEquals("minecraft:diamond_sword", LegacyMaterials.modernId("DIAMOND_SWORD", 0));
        assertEquals("minecraft:prismarine_shard", LegacyMaterials.modernId("minecraft:prismarine_shard", 0));
    }
}
