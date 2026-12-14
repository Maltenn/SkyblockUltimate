package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The items module through the real wiring: tooltips and slot overlays as the game asks for them. */
class ItemsTest {
    @TempDir
    Path folder;

    private ReplayHarness harness;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"),
                modules.toArray(ModuleDescriptor[]::new));
        harness.prices().bazaar("ENCHANTED_DIAMOND", 170.5, 160)
                .bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 2_100_000, 1_900_000)
                .lowestBin("HYPERION", 950_000_000)
                .lowestBin("ENDER_DRAGON;4", 600_000_000)
                .npc("ENCHANTED_DIAMOND", 128)
                .npc("GOD_POTION_2", 0.5);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private static SkyblockItem item(String json, String name, int count, String... lore) {
        return ItemReader.read(ItemReader.parseJson(json), name, List.of(lore), count).orElseThrow();
    }

    private List<String> tooltip(SkyblockItem item) {
        return harness.services().tooltips().lines(item).stream().map(TooltipLine::text).toList();
    }

    private Optional<String> slotText(SkyblockItem item) {
        return harness.services().slotOverlays().decoration(item, Optional.empty()).flatMap(SlotDecoration::text);
    }

    @Test
    void priceLinesForAStack() {
        List<String> lines = tooltip(item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 64,
                "RARE"));
        assertEquals(List.of("Bazaar (x64): Buy 10.9k (170.5 each) / Sell 10.2k (160 each)",
                "NPC sell: 8.2k (128 each)"), lines);
    }

    @Test
    void lowestBinForAPetAndABook() {
        assertTrue(tooltip(item("{\"id\":\"PET\",\"petInfo\":\"{\\\"type\\\":\\\"ENDER_DRAGON\\\",\\\"tier\\\":\\\"LEGENDARY\\\"}\"}",
                "[Lvl 100] Ender Dragon", 1)).contains("Lowest BIN: 600M"));
        assertTrue(tooltip(item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"ultimate_wise\":5}}", "Enchanted Book", 1))
                .contains("Bazaar: Buy 2.1M / Sell 1.9M"));
    }

    @Test
    void settingsSwitchLinesOff() {
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(PriceTooltips.NPC, false);
        settings.set(PriceTooltips.STACK, false);
        assertEquals(List.of("Bazaar: Buy 170.5 / Sell 160"),
                tooltip(item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 64, "RARE")));
    }

    @Test
    void upgradeAudit() {
        SkyblockItem bare = item("{\"id\":\"LIVID_DAGGER\",\"dungeon_item_level\":2,\"hot_potato_count\":10}",
                "Livid Dagger", 1, "LEGENDARY DUNGEON SWORD");
        assertTrue(tooltip(bare).contains("Missing: Recombobulator, Reforge, 5 Fuming Potato Books, The Art of War, 3 stars"));
        SkyblockItem done = item("{\"id\":\"HYPERION\",\"modifier\":\"heroic\",\"rarity_upgrades\":1,\"upgrade_level\":5,"
                + "\"hot_potato_count\":15,\"art_of_war_count\":1}", "Heroic Hyperion", 1, "a MYTHIC DUNGEON SWORD a");
        assertTrue(tooltip(done).stream().noneMatch(line -> line.startsWith("Missing")));
        SkyblockItem block = item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 1, "RARE");
        assertTrue(tooltip(block).stream().noneMatch(line -> line.startsWith("Missing")));
    }

    @Test
    void slotText() {
        assertEquals(Optional.of("100"), slotText(item(
                "{\"id\":\"PET\",\"petInfo\":\"{\\\"type\\\":\\\"ENDER_DRAGON\\\",\\\"tier\\\":\\\"LEGENDARY\\\"}\"}",
                "[Lvl 100] Ender Dragon", 1)));
        assertEquals(Optional.of("2"), slotText(item("{\"id\":\"HYPERION\",\"upgrade_level\":7}", "Hyperion", 1)));
        assertEquals(Optional.of("V"), slotText(item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"ultimate_wise\":5}}",
                "Enchanted Book", 1)));
        assertEquals(Optional.of("XI"), slotText(item("{\"id\":\"COBBLESTONE_GENERATOR_11\"}", "Cobblestone Minion XI", 1)));
        assertEquals(Optional.of("268"), slotText(item("{\"id\":\"NEW_YEAR_CAKE\",\"new_years_cake\":268}", "New Year Cake", 1)));
        assertTrue(slotText(item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 1)).isEmpty());
    }

    @Test
    void cookieAndBits() {
        assertEquals(3L * 86_400 + 4 * 3_600 + 12 * 60, CookieAndBits.cookieSeconds("", List.of("3d 4h 12m")).getAsLong());
        assertEquals(2 * 3_600 + 5 * 60, CookieAndBits.cookieSeconds("2h 5m", List.of()).getAsLong());
        assertEquals(0, CookieAndBits.cookieSeconds("", List.of("Not active! Obtain booster cookies")).getAsLong());
        assertTrue(CookieAndBits.cookieSeconds("", List.of("something else")).isEmpty());
        assertEquals("3d 4h", CookieAndBits.duration(3L * 86_400 + 4 * 3_600 + 59));

        SkyblockItem shopItem = item("{\"id\":\"GOD_POTION_2\"}", "God Potion", 1, "Cost", "1,500 Bits", "", "Click to trade!");
        harness.prices().bazaar("GOD_POTION_2", 0, 3_000_000);
        assertTrue(tooltip(shopItem).contains("Coins per Bit: 2k"));
        assertTrue(harness.hud().widgets().contains(io.github.maltenn.skyblockultimate.api.Id.of("items.cookie_bits")));
    }
}
