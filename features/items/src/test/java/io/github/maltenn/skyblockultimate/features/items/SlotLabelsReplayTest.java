package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SlotLabelsTest.item;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlotLabelsReplayTest {
    private ReplayHarness game;
    private SlotOverlayRegistry overlays;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        overlays = game.services().slotOverlays();
    }

    private void label(SkyblockItem item, String value, int colour) {
        assertEquals(Optional.of(SlotDecoration.text(value, colour)), overlays.decoration(item, Optional.empty()));
    }

    @Test
    void existingKindsWinAndItemsExpire() {
        var star = item("{\"id\":\"FIRST_MASTER_STAR\"}", "First Master Star");
        label(star, "1", RED);
        label(item("{\"id\":\"KEY\"}", "Burning Kuudra Key"), "3", GREEN);
        label(item("{\"id\":\"RANCHERS_BOOTS\"}", "Boots", "Current Speed Cap: 450"), "450", RED);
        label(item("{\"id\":\"FIRST_MASTER_STAR\",\"upgrade_level\":4}", "Star"), "4", GOLD);
        var pet = item("{\"id\":\"PET\",\"petInfo\":{\"type\":\"RABBIT\",\"tier\":\"COMMON\"}}",
                "[Lvl 99] Rabbit", "Current Bonus: 3");
        assertEquals(Optional.of(SlotDecoration.small("99", WHITE)), overlays.decoration(pet, Optional.empty()));
        game.kernel().settings().set(MASTER_STAR, false);
        for (int i = 0; i < 20; i++) overlays.tick();
        assertTrue(overlays.decoration(star, Optional.empty()).isEmpty());
    }

    private static MenuItem icon(String name, String... lore) {
        return new MenuItem(22, "minecraft:player_head", Optional.empty(), 1, name, List.of(lore));
    }

    private static Menu menu(String type, String title, MenuItem... slots) {
        return new Menu(type, title, Optional.empty(), 54, List.of(slots));
    }

    private void check(Setting<Boolean> setting, String type, String title, MenuItem slot, String value, int colour) {
        check(setting, type, title, slot, SlotDecoration.text(value, colour));
    }

    private void check(Setting<Boolean> setting, String type, String title, MenuItem slot, SlotDecoration mark) {
        Menu menu = menu(type, title, slot);
        var expected = Optional.of(mark);
        assertEquals(expected, overlays.menuSlotDecoration(slot, menu), title);
        game.kernel().settings().set(setting, false);
        assertTrue(overlays.menuSlotDecoration(slot, menu).isEmpty(), title);
        game.kernel().settings().reset(setting);
        assertEquals(expected, overlays.menuSlotDecoration(slot, menu));
        absent("unknown", "Storage", slot);
    }

    private void absent(String type, String title, MenuItem slot) {
        assertTrue(overlays.menuSlotDecoration(slot, menu(type, title, slot)).isEmpty(), slot.name());
    }

    @Test
    void levelFamiliesAndUpgrades() {
        check(SKYBLOCK_LEVEL, "skyblock_menu", "SkyBlock Menu", icon("Leveling", "SkyBlock Level: 202"), "202", AQUA);
        check(BESTIARY_TIER, "unknown", "(1/2) Bestiary ➜ Hub", icon("Zombie IX", "Kills: 1,234", "Deaths: 3"), "9", WHITE);
        check(BESTIARY_TIER, "bestiary", "Bestiary ➜ Hub", icon("Zombie 12", "Kills: 9,876,543", "Overall Progress: 100%"), "12", GOLD);
        absent("unknown", "Bestiary ➜ Hub", new MenuItem(22, "minecraft:gray_dye", Optional.empty(), 1, "Wolf V", List.of("Kills: 4")));
        absent("unknown", "Bestiary ➜ Hub", icon("Wolf V"));
        absent("unknown", "Bestiary ➜ Hub", icon("Wolf", "Kills: 4"));
        check(UPGRADE_TIER, "unknown", "Crop Upgrades", icon("Wheat", "Current Tier: 9/9"), "9", GOLD);
        check(UPGRADE_TIER, "garden_upgrades", "Garden Upgrades", icon("Plots", "Current Tier: 3/5"), "3", WHITE);
        absent("unknown", "Composter Upgrades", icon("Speed", "Current Tier: 3/5"));
    }

    @Test
    void tuningAndGuides() {
        check(STATS_TUNING, "stats_tuning", "Stats Tuning", icon("Speed", "Points: 3"), "3", WHITE);
        check(STATS_TUNING, "stats_tuning", "Stats Tuning",
                icon("Tuning", "Tuning Points: 42", "Unassigned Points: 2"), "2", GOLD);
        absent("stats_tuning", "Stats Tuning", icon("Speed", "Points: 0"));
        absent("stats_tuning", "Stats Tuning", icon("Summary", "Tuning Points: 12", "Unassigned Points: 0"));
        check(GUIDE_MARKS, "unknown", "Guide ➜ Hub", icon("✔ Meet the Villagers"), "✔", GREEN);
        check(GUIDE_MARKS, "unknown", "Guide ➜ Mining", icon("✖ Reach Mining V"), "✖", RED);
        check(GUIDE_MARKS, "unknown", "Power Stones Guide", icon("Stone", "Learned: Not Yet"), "✖", RED);
        check(GUIDE_MARKS, "unknown", "Power Stones Guide", icon("Stone", "Learned: Yes"), "✔", GREEN);
    }

    @Test
    void classesAndBooks() {
        check(DUNGEON_LEVELS, "unknown", "Dungeon Classes", icon("[Lvl 32] Tank"), "32", WHITE);
        check(DUNGEON_LEVELS, "unknown", "The Catacombs", icon("Catacombs XXV"), "25", WHITE);
        check(DUNGEON_LEVELS, "unknown", "Dungeoneering", icon("Healer XX ✯"), "20", WHITE);
        absent("unknown", "Dungeoneering", icon("Boss Collections", "Catacombs Level: 24"));
        absent("unknown", "Dungeon Classes", icon("[Lvl 33] Rabbit"));
        for (String type : List.of("bazaar_category", "bazaar_item")) {
            var wise = book("Ultimate Wise V");
            assertEquals(Optional.of(SlotDecoration.text("V", AQUA).withCorner("Wse", PINK)),
                    overlays.menuSlotDecoration(wise, menu(type, "Bazaar", wise)));
            game.kernel().settings().set(BOOK_NAME, false);
            check(BOOK_LEVEL, type, "Bazaar", wise, "V", AQUA);
            check(BOOK_LEVEL, type, "(1/4) Enchantments ➜ Normal Enc", book("Angler 6"), "VI", AQUA);
            game.kernel().settings().reset(BOOK_NAME);
            absent(type, "Bazaar", book("BUY Ultimate Wise V"));
            absent(type, "Bazaar", book("SELL Ultimate Wise V"));
            absent(type, "Bazaar", book("Wisdom 1-5"));
            absent(type, "Bazaar", icon("Ultimate Wise V"));
        }
    }

    private static MenuItem book(String name) {
        return new MenuItem(22, "minecraft:enchanted_book", Optional.empty(), 1, name, List.of());
    }

    @Test
    void shopSelectionComesOnlyFromThisMenu() {
        var tab = new MenuItem(2, "minecraft:chest", Optional.empty(), 1, "Account & Profile Upgrades", List.of());
        var marker = new MenuItem(11, "minecraft:lime_stained_glass_pane", Optional.empty(), 1, "", List.of());
        for (String state : List.of("MAXED!", "Upgrading...", "Click to claim!", "Available")) {
            var upgrade = icon("Island Size III", "MAXED!", state);
            var shop = menu("community_shop", "Community Shop", tab, marker, upgrade);
            assertTrue(overlays.menuSlotDecoration(upgrade, shop).isEmpty());
            game.kernel().settings().set(COMMUNITY_UPGRADES, true);
            var expected = switch (state) {
                case "MAXED!" -> SlotDecoration.text("Max", GOLD);
                case "Upgrading..." -> SlotDecoration.text("...", AQUA);
                case "Click to claim!" -> SlotDecoration.text("✔", GREEN);
                default -> SlotDecoration.text("3", WHITE);
            };
            assertEquals(Optional.of(expected), overlays.menuSlotDecoration(upgrade, shop));
            var other = menu("community_shop", "Community Shop", tab, upgrade);
            assertTrue(overlays.menuSlotDecoration(upgrade, other).isEmpty());
            game.kernel().settings().reset(COMMUNITY_UPGRADES);
            assertTrue(overlays.menuSlotDecoration(upgrade, shop).isEmpty());
        }
        // Tabs and the info row are not upgrades, even with a level in the name.
        game.kernel().settings().set(COMMUNITY_UPGRADES, true);
        var top = new MenuItem(4, "minecraft:player_head", Optional.empty(), 1, "Island Size III", List.of("Available"));
        assertTrue(overlays.menuSlotDecoration(top, menu("community_shop", "Community Shop", tab, marker, top)).isEmpty());
        game.kernel().settings().reset(COMMUNITY_UPGRADES);
    }

    @Test
    void referenceMenuVariants() {
        check(BESTIARY_TIER, "bazaar_item", "Fishing ➜ Spooky",
                icon("Blobfish XIV", "Kills: 1,234", "Overall Progress: 100% (MAX!)"), "14", GOLD);
        check(GUIDE_MARKS, "bazaar_item", "Guide ➜ Hub", icon("✔Meet the Villagers"), "✔", GREEN);
        check(GUIDE_MARKS, "unknown", "Power Stones Guide", icon("Stone", "Learned: Not Yet ✖"), "✖", RED);
        check(STATS_TUNING, "stats_tuning", "Stats Tuning", icon("Speed", "Stat has: 1 point"), "1", WHITE);
        check(STATS_TUNING, "stats_tuning", "Stats Tuning", icon("Summary", "Unassigned Points: 3!!!"), "3", GOLD);
        check(DUNGEON_LEVELS, "unknown", "Dungeon Classes", icon("Mage XX ✯"), "20", WHITE);
    }

    private static MenuItem at(int slot, String item, String name, String... lore) {
        return new MenuItem(slot, item, Optional.empty(), 1, name, List.of(lore));
    }

    @Test
    void chipsShowWhatIsLeft() {
        check(CHIP_LEVELS, "unknown", "Manage Chips", icon("Vermin Vaporizer Chip", "Level 5/10"), "5", WHITE);
        check(CHIP_LEVELS, "unknown", "Manage Chips", icon("Vermin Vaporizer Chip", "Level 10/10"), "10", AQUA);
        check(CHIP_LEVELS, "unknown", "Manage Chips", icon("Vermin Vaporizer Chip", "Level 20/20"), "20", GOLD);
        check(CHIP_LEVELS, "unknown", "Manage Chips", icon("Vermin Vaporizer Chip", "Level 3"), "3", WHITE);
        absent("unknown", "Manage Chips", at(22, "minecraft:gray_dye", "Chip", "Level 0/10"));
        absent("unknown", "Manage Chips", at(17, "minecraft:player_head", "Chip", "Level 5/10"));
        absent("unknown", "Manage Chips", icon("Chip", "A chip", "Level 5/10"));
        absent("unknown", "Manage Chips", icon("Chip"));
    }

    @Test
    void essenceShopsAndAmounts() {
        String shop = "Wither Essence Shop";
        check(ESSENCE_PERKS, "unknown", shop, icon("Forbidden Strength IV", "Cost: 100 Wither Essence"), "3", WHITE);
        check(ESSENCE_PERKS, "unknown", shop, icon("Forbidden Strength V", "UNLOCKED"), "5", GOLD);
        absent("unknown", shop, icon("Forbidden Strength I", "Cost: 10 Wither Essence"));
        absent("unknown", shop, icon("Close"));
        check(ESSENCE_AMOUNT, "unknown", shop, icon("Wither Essence", "Your Wither Essence: 2,275"), "2.3k", AQUA);
        check(ESSENCE_AMOUNT, "unknown", "Your Essence", icon("Wither Essence", "You currently own 950"), "950", AQUA);
        check(ESSENCE_AMOUNT, "unknown", "Essence Guide",
                icon("Undead Essence", "Info", "Your Undead Essence: 12,664", "", "Click to view!"), "13k", AQUA);
        absent("unknown", "Essence Guide", icon("Go Back", "Your Undead Essence: 12,664"));
        // A finished perk needs its own line; the switch for amounts does not bring perks back.
        game.kernel().settings().set(ESSENCE_PERKS, false);
        absent("unknown", shop, icon("Forbidden Strength V", "UNLOCKED"));
    }

    @Test
    void choosePetReadsTheRuleFirst() {
        for (String title : List.of("Choose Pet", "(1/3) Choose Pet")) {
            check(AUTOPET_LEVEL, "unknown", title, icon("[Lvl 87] Black Cat"), SlotDecoration.small("87", WHITE));
            check(AUTOPET_LEVEL, "unknown", title, icon("\u2B50 [Lvl 139] Golden Dragon"), SlotDecoration.small("139", WHITE));
            absent("unknown", title, icon("\u2B50 [Lvl 100] Bee"));
            absent("unknown", title, icon("[Lvl 200] [122✦] Golden Dragon"));
        }
        check(AUTOPET_LEVEL, "unknown", "Choose Pet", icon("Rule 1", "Equip: \u2B50 [Lvl 42] Tiger"),
                SlotDecoration.small("42", WHITE));
        absent("unknown", "Choose Pet", icon("Rule 1", "Equip: [Lvl 42] Tiger", "Except if:"));
        absent("unknown", "Choose Pet", icon("Go Back"));
        absent("unknown", "Choose Pet", at(8, "minecraft:player_head", "[Lvl 87] Black Cat"));
        absent("unknown", "Choose Pet", at(22, "minecraft:bone", "[Lvl 87] Black Cat"));
    }

    @Test
    void bingoRanksOnlyForFinishedGoals() {
        check(BINGO_PLACE, "unknown", "Bingo Card",
                icon("Goal", "You were the 1,421st to reach this goal!", "", "GOAL REACHED"), "1421", GOLD);
        absent("unknown", "Bingo Card", icon("Goal", "You were the 12,000th to reach this goal!", "GOAL REACHED"));
        absent("unknown", "Bingo Card", icon("Goal", "You were the 3rd to"));
        absent("unknown", "Bingo Card", icon("Goal", "GOAL REACHED"));
        check(DUNGEON_LEVELS, "unknown", "Ready Up", icon("[Lvl 32] Tank"), "32", WHITE);
    }

    @Test
    void aCornerLeavesRoomForOtherFeatures() {
        var tool = item("{\"id\":\"AXE\"}", "Axe", "Part of a Toolkit!");
        assertEquals(Optional.of(SlotDecoration.corner("\u2752", RED)), overlays.decoration(tool, Optional.empty()));
        overlays.add(Id.of("test.other"), (item, menu) -> Optional.of(SlotDecoration.text("7", GREEN)));
        assertEquals(Optional.of(SlotDecoration.text("7", GREEN).withCorner("\u2752", RED)),
                overlays.decoration(tool, Optional.empty()));
    }

    @Test
    void tabMenuSaysWhatIsOn() {
        check(TAB_WIDGETS, "unknown", "Widgets on Private Island", icon("Profile", "Currently: ALWAYS ENABLED"), "\u2714", GREEN);
        check(TAB_WIDGETS, "unknown", "(1/2) Widgets on Galatea", icon("Pet", "Currently: DISABLED"), "\u2716", RED);
        check(TAB_WIDGETS, "unknown", "Profile Widget Settings", icon("Bank", "Shows it", "Click to disable!"), "\u2714", GREEN);
        absent("unknown", "Profile Widget Settings", icon("Order", "Click to edit!"));
        absent("unknown", "Widgets in Crystal Hollows", icon("Go Back"));
    }

    @Test
    void theKeyHidesOnlyLabels() {
        var star = item("{\"id\":\"FIRST_MASTER_STAR\"}", "First Master Star");
        overlays.labelKey(true, false);
        label(star, "1", RED);
        overlays.labelKey(true, true);
        assertTrue(overlays.decoration(star, Optional.empty()).isEmpty());
        var other = overlays.add(Id.of("test.marks"), (item, menu) -> Optional.of(SlotDecoration.text("x", AQUA)));
        label(star, "x", AQUA);
        other.close();
        overlays.labelKey(true, false);
        label(star, "1", RED);
        game.kernel().settings().set(KEY, "hold_to_show");
        assertTrue(overlays.decoration(star, Optional.empty()).isEmpty());
        overlays.labelKey(true, true);
        label(star, "1", RED);
        overlays.labelKey(false, false);
        label(star, "1", RED);
        game.kernel().settings().set(KEY, "press_to_switch");
        overlays.labelKey(true, true);
        overlays.labelKey(true, false);
        assertTrue(overlays.decoration(star, Optional.empty()).isEmpty());
        game.warp("mini9", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        assertTrue(overlays.decoration(star, Optional.empty()).isEmpty(), "a warp keeps the choice");
        overlays.labelKey(true, true);
        label(star, "1", RED);
    }
}
