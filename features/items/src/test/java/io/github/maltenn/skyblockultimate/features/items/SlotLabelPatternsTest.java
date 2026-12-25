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
                Map.entry(SlotLabelPatterns.ACCESSORY_COUNTER, "Counter: None yet!"),
                Map.entry(SlotLabelPatterns.DUNGEON_POTION, "Dungeon Potion"),
                Map.entry(SlotLabelPatterns.RANCHER_SPEED, "Speed: +50"),
                Map.entry(SlotLabelPatterns.EVOLVING_BONUS, "Current Bonus: +"),
                Map.entry(SlotLabelPatterns.EGG_DISTANCE, "Blocks Walked: 4,20"),
                Map.entry(SlotLabelPatterns.LARVA_HARVESTS, "You may harvest larvas."),
                Map.entry(SlotLabelPatterns.VACUUM_PESTS, "Pests Killed: 20"),
                Map.entry(SlotLabelPatterns.LISTED, "Seller rating: 1"),
                Map.entry(SlotLabelPatterns.SKYBLOCK_LEVEL, "SkyBlock Level: X"),
                Map.entry(SlotLabelPatterns.BESTIARY_FAMILY, "Bestiary"),
                Map.entry(SlotLabelPatterns.BESTIARY_KILLS, "Kills: "),
                Map.entry(SlotLabelPatterns.BESTIARY_COMPLETE, "Overall Progress: 99%"),
                Map.entry(SlotLabelPatterns.UPGRADE_MENU, "Composter Upgrades"),
                Map.entry(SlotLabelPatterns.UPGRADE_TIER, "Current Tier: 3"),
                Map.entry(SlotLabelPatterns.TUNING_STAT, "Unassigned Points: 5"),
                Map.entry(SlotLabelPatterns.TUNING_UNASSIGNED, "Assigned Points: 3"),
                Map.entry(SlotLabelPatterns.GUIDE, "Rift Guide"),
                Map.entry(SlotLabelPatterns.GUIDE_MARK, "Craft ✔"),
                Map.entry(SlotLabelPatterns.STONE_LEARNED, "Learned: Maybe"),
                Map.entry(SlotLabelPatterns.UPGRADE_STATE, "Claim cost: 2"),
                Map.entry(SlotLabelPatterns.DUNGEON_MENU, "Catacombs Floor VII"),
                Map.entry(SlotLabelPatterns.CLASS_LEVEL, "[Lvl 1] Rabbit"),
                Map.entry(SlotLabelPatterns.CATACOMBS, "Catacombs Floor VII"),
                Map.entry(SlotLabelPatterns.LEVEL_SUFFIX, "Zombie"),
                Map.entry(SlotLabelPatterns.BAZAAR_BOOK, "BUY Sharpness V"),
                Map.entry(SlotLabelPatterns.CHIP_MENU, "Manage Crops"),
                Map.entry(SlotLabelPatterns.CHIP_LEVEL, "Level V"),
                Map.entry(SlotLabelPatterns.ESSENCE_MENU, "Wither Essence Shop"),
                Map.entry(SlotLabelPatterns.ESSENCE_OWNED, "You currently own none"),
                Map.entry(SlotLabelPatterns.CHOOSE_PET, "Choose Pet Skin"),
                Map.entry(SlotLabelPatterns.PET_LEVEL, "Unequip: [Lvl 3] Bee"),
                Map.entry(SlotLabelPatterns.PET_EXCEPTION, "Only if:"),
                Map.entry(SlotLabelPatterns.BINGO_CARD, "Bingo Shop"),
                Map.entry(SlotLabelPatterns.BINGO_DONE, "GOAL NOT REACHED"),
                Map.entry(SlotLabelPatterns.BINGO_RANK, "You were the first to"),
                Map.entry(SlotLabelPatterns.TOOLKIT, "Hunting Toolkit"),
                Map.entry(SlotLabelPatterns.BREW_IDLE, "Orange Dye"),
                Map.entry(SlotLabelPatterns.BREW_TIME, "Brewing Time: 20s"),
                Map.entry(SlotLabelPatterns.TAB_MENU, "Widgets"),
                Map.entry(SlotLabelPatterns.TAB_PAGE, "Widget Settings"),
                Map.entry(SlotLabelPatterns.TAB_STATE, "Currently: "),
                Map.entry(SlotLabelPatterns.TAB_CLICK, "Click to edit!"));
        for (var pattern : SlotLabelPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
            assertFalse(pattern.compiled().matcher(misses.get(pattern)).matches(), pattern.key().toString());
        }
    }
}
