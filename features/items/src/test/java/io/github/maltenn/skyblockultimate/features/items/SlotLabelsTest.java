package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SlotText.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SlotLabelsTest {
    private SettingsStore settings;

    @BeforeEach
    void setup() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        settings = new SettingsStore(thread);
    }

    static SkyblockItem item(String data, String name, String... lore) {
        return ItemReader.read(ItemReader.parseJson(data), name, List.of(lore), 1).orElseThrow();
    }

    private static SkyblockItem stack(String id, String... lore) {
        return item("{\"id\":\"" + id + "\"}", id, lore);
    }

    @Test
    void petGearSharesSpaceWithLevelAndRespectsStackCount() {
        var prices = new FixedPrices().name("MYSTERY", "Glowing Charm");
        Map.of("PET_ITEM_EXP_SHARE", "ES", "PET_ITEM_TIER_BOOST", "TB", "PET_ITEM_LUCKY_CLOVER", "LC",
                "PET_ITEM_TEXTBOOK", "TX", "MINOS_RELIC", "MR", "MYSTERY", "GC", "PET_ITEM_NEW_GEAR", "NG")
                .forEach((id, text) -> assertEquals(text, PetItemLabel.of(id, prices)));
        var pet = Map.of("id", "PET", "petInfo", Map.of("type", "SQUID", "tier", "COMMON", "heldItem", "MYSTERY"));
        var single = ItemReader.read(pet, "[Lvl 8] Squid", List.of(), 1).orElseThrow();
        var stack = ItemReader.read(pet, "[Lvl 8] Squid", List.of(), 2).orElseThrow();
        var level = SlotDecoration.small("8", WHITE);
        assertEquals(level, decorate(single, settings, prices).orElseThrow(), "no letters unless asked for");
        settings.set(PET_ITEM, true);
        assertEquals(level.withCorner("GC", AQUA), decorate(single, settings, prices).orElseThrow());
        assertEquals(level, decorate(stack, settings, prices).orElseThrow());
        settings.set(PET_LEVEL, false);
        assertEquals(SlotDecoration.corner("GC", AQUA), decorate(stack, settings, prices).orElseThrow());
        settings.set(PET_ITEM, false);
        assertTrue(decorate(single, settings, prices).isEmpty());
    }

    @Test
    void noHeldItemLeavesLevelAlone() {
        var pet = ItemReader.read(Map.of("id", "PET", "petInfo", Map.of("type", "SQUID", "tier", "COMMON")),
                "[Lvl 8] Squid", List.of(), 1).orElseThrow();
        assertEquals(SlotDecoration.small("8", WHITE), decorate(pet, settings).orElseThrow());
    }

    @Test
    void aMaxedPetShowsNoLevel() {
        for (var pet : Map.of("SQUID 100", "", "SQUID 99", "99", "GOLDEN_DRAGON 100", "100", "GOLDEN_DRAGON 200", "").entrySet()) {
            String[] part = pet.getKey().split(" ");
            var item = ItemReader.read(Map.of("id", "PET", "petInfo", Map.of("type", part[0], "tier", "LEGENDARY")),
                    "[Lvl " + part[1] + "] Pet", List.of(), 1).orElseThrow();
            assertEquals(pet.getValue(), decorate(item, settings).flatMap(SlotDecoration::text).orElse(""), pet.getKey());
        }
    }

    @Test
    void onlyWholePocketSackCounts() {
        settings.set(SACK_NAME, false);
        for (String id : List.of("INK_SACK", "ENCHANTED_INK_SACK", "POCKET_SACK_IN_A_SACK")) {
            var other = ItemReader.read(Map.of("id", id, "sack_pss", 1), "Other", List.of(), 1).orElseThrow();
            assertTrue(decorate(other, settings).isEmpty());
        }
        for (Object n : List.of(0, 1, 2, 3, -1, 4, 1.5, "2", Double.NaN, 4294967297L)) {
            var sack = ItemReader.read(Map.of("id", "LARGE_MINING_SACK", "sack_pss", n), "Sack", List.of(), 1)
                    .orElseThrow();
            assertEquals(List.of(1, 2, 3).contains(n) ? Optional.of(SlotDecoration.text(n.toString(), GREEN))
                    : Optional.empty(), decorate(sack, settings));
        }
        assertTrue(decorate(item("{\"id\":\"PET\",\"sack_pss\":1}", "Wrong"), settings).isEmpty());
    }

    private void check(Setting<Boolean> toggle, SkyblockItem item, String label, int colour) {
        assertEquals(Optional.of(SlotDecoration.text(label, colour)), SlotLabels.item(item, settings), item.name());
        settings.set(toggle, false);
        empty(item);
        settings.reset(toggle);
    }

    private void empty(SkyblockItem item) {
        assertTrue(SlotLabels.item(item, settings).isEmpty(), item.name());
    }

    @Test
    void tiersAndPotionBands() {
        check(MASTER_STAR, stack("FIRST_MASTER_STAR"), "1", RED);
        check(MASTER_STAR, stack("FIFTH_MASTER_STAR"), "5", RED);
        check(MASTER_SKULL, stack("MASTER_SKULL_TIER_7"), "7", AQUA);
        String data = "{\"id\":\"KEY\"}";
        check(KUUDRA_KEY, item(data, "Kuudra Key"), "1", WHITE);
        check(KUUDRA_KEY, item(data, "Basic Kuudra Key"), "1", WHITE);
        check(KUUDRA_KEY, item(data, "Hot Kuudra Key"), "2", AQUA);
        check(KUUDRA_KEY, item(data, "Burning Kuudra Key"), "3", GREEN);
        check(KUUDRA_KEY, item(data, "Fiery Kuudra Key"), "4", GOLD);
        check(KUUDRA_KEY, item(data, "Infernal Kuudra Key"), "5", RED);
        empty(item(data, "Cold Kuudra Key"));
        check(DUNGEON_POTION, item(data, "Dungeon II Potion"), "2", WHITE);
        check(DUNGEON_POTION, item(data, "Dungeon III Potion"), "3", AQUA);
        check(DUNGEON_POTION, item(data, "Dungeon VI Potion"), "6", GOLD);
        empty(item(data, "Dungeon VIII Potion"));
    }

    @Test
    void capAndDistancePreferDataAndFallBackToLore() {
        var boots = item("{\"id\":\"RANCHERS_BOOTS\",\"ranchers_speed\":410}", "Boots", "Current Speed Cap: 300");
        check(RANCHERS_SPEED, boots, "410", RED);
        check(RANCHERS_SPEED, stack("RANCHERS_BOOTS", "Speed: +50", "Current Speed Cap: 399"), "399", GREEN);
        settings.set(RANCHERS_CAP, 410L);
        check(RANCHERS_SPEED, boots, "410", GREEN);
        check(RANCHERS_SPEED, stack("RANCHERS_BOOTS", "Current Speed Cap: 1000"), "1k", RED);
        check(PREHISTORIC_EGG, item("{\"id\":\"PREHISTORIC_EGG\",\"blocks_walked\":4200}", "Egg"), "4.2k", WHITE);
        check(PREHISTORIC_EGG, stack("PREHISTORIC_EGG", "Blocks Walked: 12,000"), "12k", WHITE);
        empty(stack("RANCHERS_BOOTS"));
        empty(stack("RANCHERS_BOOTS", "Speed: +50"));
        empty(stack("PREHISTORIC_EGG"));
    }

    @Test
    void bonusesHarvestsAndOwnedVacuums() {
        check(EVOLVING, stack("DISCRITE", "Current Bonus: +12.5\ue010 Health"), "12.5", GREEN);
        check(EVOLVING, stack("DARK_CACAO_TRUFFLE", "Current Bonus: +14\ue051 Cocoa Beans Fortune"), "14", GREEN);
        check(EVOLVING, stack("ROSEWATER_FLASK", "Current Bonus: +2 Growth Stages"), "2", GREEN);
        empty(stack("NEW_ITEM", "Current Bonus: +12"));
        for (int n = 0; n <= 4; n++) {
            check(LARVA_HOOK, stack("LARVA_HOOK", "You may harvest " + n + " larvas per hook."), "" + n, n < 2 ? RED : n < 4 ? GOLD : GREEN);
        }
        check(VACUUM_PESTS, stack("TURBO_VACUUM", "Pests in Bag: 39"), "39", WHITE);
        check(VACUUM_PESTS, stack("HOOVERIUS", "Pests Stored: 40"), "40+", GOLD);
        check(VACUUM_PESTS, stack("VACUUM", "Pests Stored: 1,200"), "1.2k", GOLD);
        empty(stack("VACUUM", "Seller: Pat", "Pests Stored: 40"));
        empty(stack("VACUUM", "Pests Stored: 1", "Trading with: Pat"));
    }

    @Test
    void malformedOrHugeNumbers() {
        String huge = "9".repeat(5000);
        empty(stack("MASTER_SKULL_TIER_" + huge));
        empty(stack("MASTER_SKULL_TIER_X"));
        empty(stack("MOBY_DUCK", "Current Bonus: +..%", "Current Bonus: " + huge));
        empty(stack("VACUUM", "Pests: 1,,2"));
        empty(stack("LARVA_HOOK", "You may harvest " + huge + " larvas per hook."));
        empty(item("{\"id\":\"PREHISTORIC_EGG\",\"blocks_walked\":-22}", "Egg"));
    }

    @Test
    void liveItemVariants() {
        check(RANCHERS_SPEED, stack("RANCHERS_BOOTS", "Current Speed Cap: 400 500"), "500", RED);
        check(EVOLVING, stack("TRAINING_WEIGHTS", "Time Held: 0 Minutes", "Strength Gain: +12\ue00d"), "12", GREEN);
        check(EVOLVING, stack("BOTTLE_OF_JYRRE", "Intelligence Bonus: 7"), "7", GREEN);
        check(EVOLVING, stack("MOBY_DUCK", "Current Bonus: +30\u262f Fishing Wisdom"), "30", GREEN);
        check(VACUUM_PESTS, stack("VACUUM", "Vacuum Bag: 1 Pest"), "1", WHITE);
        check(VACUUM_PESTS, stack("VACUUM", "Vacuum Bag: 444 Pests"), "40+", GOLD);
        empty(stack("VACUUM", "Click to trade!", "Vacuum Bag: 1,652 Pests"));
    }

    @Test
    void headsAndEditions() {
        String[] bosses = {"BONZO", "SCARF", "PROFESSOR", "THORN", "LIVID", "SADAN", "NECRON"};
        for (int floor = 1; floor <= bosses.length; floor++) {
            check(DUNGEON_HEAD, stack("GOLD_" + bosses[floor - 1] + "_HEAD"), "" + floor, GOLD);
            check(DUNGEON_HEAD, stack("DIAMOND_" + bosses[floor - 1] + "_HEAD"), "" + floor, AQUA);
        }
        empty(stack("GOLD_BLOCK_HEAD"));
        empty(stack("BONZO_MASK"));
        check(EDITION, item("{\"id\":\"SPACE_HELMET\",\"edition\":42}", "Space Helmet"), "42", GOLD);
        check(EDITION, item("{\"id\":\"SPACE_HELMET\",\"edition\":9999}", "Space Helmet"), "9999", WHITE);
        empty(item("{\"id\":\"SPACE_HELMET\",\"edition\":10000}", "Space Helmet"));
        empty(item("{\"id\":\"SPACE_HELMET\",\"edition\":0}", "Space Helmet"));
    }

    @Test
    void secondCornerNamesBooksAndMarksToolkitTools() {
        var wise = item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"ultimate_wise\":5}}", "Enchanted Book");
        var both = SlotDecoration.text("V", AQUA).withCorner("Wse", PINK);
        assertEquals(Optional.of(both), SlotText.decorate(wise, settings));
        settings.set(BOOK_LEVEL, false);
        assertEquals(Optional.of(SlotDecoration.corner("Wse", PINK)), SlotText.decorate(wise, settings));
        settings.set(BOOK_NAME, false);
        assertTrue(SlotText.decorate(wise, settings).isEmpty());
        settings.reset(BOOK_LEVEL);
        assertEquals(Optional.of(SlotDecoration.text("V", AQUA)), SlotText.decorate(wise, settings));
        settings.reset(BOOK_NAME);
        var sharp = item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"sharpness\":6}}", "Enchanted Book");
        assertEquals(Optional.of(SlotDecoration.text("VI", AQUA).withCorner("Sha", WHITE)), SlotText.decorate(sharp, settings));
        assertTrue(SlotText.decorate(item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"sharpness\":6,\"smite\":6}}",
                "Enchanted Book"), settings).isEmpty());

        var axe = stack("AXE", "Damage: +5", "Part of a Toolkit!");
        assertEquals(Optional.of(SlotDecoration.corner("\u2752", RED)), SlotText.decorate(axe, settings));
        settings.set(TOOLKIT_MARK, false);
        assertTrue(SlotText.decorate(axe, settings).isEmpty());
        assertTrue(SlotText.decorate(stack("AXE", "Goes in the Hunting Toolkit"), settings).isEmpty());
    }

    /** Lines as in the live recording of 2026-12-14, with other numbers. */
    @Test
    void accessoriesThatCount() {
        check(COUNTERS, stack("BLOOD_GOD_CREST", "Grants +1 Strength per digit on", "Counter: 123,456"), "123k", WHITE);
        check(COUNTERS, stack("RUNEBOOK", "Counter: 500"), "500", WHITE);
        check(COUNTERS, stack("PULSE_RING", "Charge: 200,000 Thunder"), "200k", WHITE);
        check(COUNTERS, stack("SOULFLOW_BATTERY", "Internalized: 12,345\u2E0E Soulflow"), "12k", AQUA);
        check(COUNTERS, stack("ARCHAEOLOGIST_COMPASS", "Relics Found: 7/28"), "7", WHITE);
        check(COUNTERS, stack("BEASTMASTER_CREST_RARE", "Kills to next upgrade: 1,200/2,500"), "48%", WHITE);
        empty(stack("BLOOD_GOD_SIGIL", "Counter: None yet!"));
        empty(stack("RUNEBOOK", "Counter: 1,000"));
        empty(stack("GENERAL_MEDALLION", "Counter: 10,000"));
        empty(stack("ARCHAEOLOGIST_COMPASS", "Relics Found: 28/28"));
        empty(stack("SOME_OTHER_ITEM", "Counter: 500"));
    }

    @Test
    void sacksNameTheirKindInTheCorner() {
        var sack = item("{\"id\":\"LARGE_ENCHANTED_FISHING_SACK\",\"sack_pss\":2}", "Large Enchanted Fishing Sack");
        assertEquals(Optional.of(SlotDecoration.text("2", GREEN).withCorner("Fi", PINK)), SlotText.decorate(sack, settings));
        settings.set(SACK_NAME, false);
        assertEquals(Optional.of(SlotDecoration.text("2", GREEN)), SlotText.decorate(sack, settings));
        var kinds = new java.util.HashMap<String, String>();
        // The sacks of NEU-REPO items/ (MIT); metals of trophy fish and frogs share one kind.
        for (String kind : List.of("AGRONOMY", "BAIT", "CANDY", "COMBAT", "CRYSTAL_HOLLOWS", "DRAGON", "DUNGEON", "DWARVEN_MINES",
                "EVENTS", "FISHING", "FLOWER", "FORAGING", "GARDEN", "GEMSTONE", "HUSBANDRY", "LAVA_FISHING", "MINING", "MUTATIONS",
                "NETHER", "RUNE", "SILVER_TROPHY_FISHING", "SILVER_TROPHY_FROG", "SLAYER", "VINYL", "WINTER", "WITCH")) {
            String before = kinds.put(SlotLabels.sackName("LARGE_" + kind + "_SACK"), kind);
            org.junit.jupiter.api.Assertions.assertNull(before, before + " and " + kind);
        }
        assertEquals("Ge", SlotLabels.sackName("EXTRA_LARGE_GEMSTONE_SACK"));
        for (String other : List.of("ENCHANTED_INK_SACK", "INK_SACK", "POCKET_SACK_IN_A_SACK", "BACKPACK"))
            assertEquals("", SlotLabels.sackName(other));
    }
}
