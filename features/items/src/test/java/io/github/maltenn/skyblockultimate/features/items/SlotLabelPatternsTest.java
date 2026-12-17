package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SlotLabelPatternsTest {
    @Test
    void examplesAndNearMisses() {
        var misses = Map.ofEntries(
                Map.entry(SlotLabelPatterns.KUUDRA_KEY, "Hot Kuudra Key Fragment"),
                Map.entry(SlotLabelPatterns.DUNGEON_POTION, "Dungeon Potion"),
                Map.entry(SlotLabelPatterns.RANCHER_SPEED, "Speed Cap: -5"),
                Map.entry(SlotLabelPatterns.EVOLVING_BONUS, "Current Bonus: +"),
                Map.entry(SlotLabelPatterns.EGG_DISTANCE, "Blocks Walked: 4,20"),
                Map.entry(SlotLabelPatterns.LARVA_HARVESTS, "Harvests Left: ?"),
                Map.entry(SlotLabelPatterns.VACUUM_PESTS, "Pests Killed: 20"),
                Map.entry(SlotLabelPatterns.LISTED, "Seller rating: 1"),
                Map.entry(SlotLabelPatterns.SKYBLOCK_LEVEL, "SkyBlock Level: X"),
                Map.entry(SlotLabelPatterns.BESTIARY_FAMILY, "Bestiary"),
                Map.entry(SlotLabelPatterns.BESTIARY_COMPLETE, "Overall Progress: 99%"),
                Map.entry(SlotLabelPatterns.UPGRADE_MENU, "Composter Upgrades"),
                Map.entry(SlotLabelPatterns.UPGRADE_TIER, "Current Tier: 3"),
                Map.entry(SlotLabelPatterns.TUNING_STAT, "Unassigned Points: 5"),
                Map.entry(SlotLabelPatterns.TUNING_UNASSIGNED, "Assigned Points: 3"),
                Map.entry(SlotLabelPatterns.GUIDE, "Rift Guide"),
                Map.entry(SlotLabelPatterns.GUIDE_MARK, "Craft ✔"),
                Map.entry(SlotLabelPatterns.STONE_LEARNED, "Learned: Maybe"),
                Map.entry(SlotLabelPatterns.UPGRADES_TAB, "Profile Upgrades"),
                Map.entry(SlotLabelPatterns.UPGRADE_STATE, "Claim cost: 2"),
                Map.entry(SlotLabelPatterns.DUNGEON_MENU, "Catacombs Floor VII"),
                Map.entry(SlotLabelPatterns.CLASS_LEVEL, "[Lvl 1] Rabbit"),
                Map.entry(SlotLabelPatterns.CATACOMBS, "Catacombs Floor VII"),
                Map.entry(SlotLabelPatterns.LEVEL_SUFFIX, "Zombie"),
                Map.entry(SlotLabelPatterns.BAZAAR_BOOK, "BUY Sharpness V"));
        for (var pattern : SlotLabelPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
            assertFalse(pattern.compiled().matcher(misses.get(pattern)).matches(), pattern.key().toString());
        }
    }
}
