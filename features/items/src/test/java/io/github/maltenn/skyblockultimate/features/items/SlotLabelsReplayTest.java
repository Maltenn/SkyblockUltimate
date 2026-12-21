package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SlotLabelsTest.item;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        label(item("{\"id\":\"PET\",\"petInfo\":{\"type\":\"RABBIT\",\"tier\":\"COMMON\"}}",
                "[Lvl 99] Rabbit", "Current Bonus: 3"), "99", WHITE);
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
        Menu menu = menu(type, title, slot);
        var expected = Optional.of(SlotDecoration.text(value, colour));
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
            check(BOOK_LEVEL, type, "Bazaar", book("Ultimate Wise V"), "V", AQUA);
            absent(type, "Bazaar", book("BUY Ultimate Wise V"));
            absent(type, "Bazaar", book("SELL Ultimate Wise V"));
            absent(type, "Bazaar", book("Ultimate Wise 5"));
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
}
