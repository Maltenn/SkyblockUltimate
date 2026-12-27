package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ValueBreakdownTest {
    private ReplayHarness game;
    private Settings settings;
    private FixedPrices prices;

    @BeforeEach
    void start(@TempDir Path folder) throws Exception {
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(ItemUpgrades.class, StarPartsTest.catalog());
        settings = game.kernel().services().get(Settings.class);
        prices = game.prices().lowestBin("HYPERION", 950_000_000).lowestBin("HELM", 100)
                .lowestBin("RECOMBOBULATOR_3000", 7_000_000).lowestBin("HOT_POTATO_BOOK", 80_000)
                .lowestBin("FUMING_POTATO_BOOK", 1_000_000).lowestBin("PERFECT_JASPER_GEM", 18_000_000)
                .lowestBin("FINE_SAPPHIRE_GEM", 25_000).lowestBin("ENCHANTMENT_ULTIMATE_WISE_5", 1_900_000)
                .lowestBin("ENCHANTMENT_CHAMPION_1", 100_000).lowestBin("ESSENCE_WITHER", 1000)
                .name("STONE", "Wither Blood").lowestBin("STONE", 2_400_000)
                .lowestBin("IMPLOSION_SCROLL", 10_000_000).lowestBin("WITHER_SHIELD_SCROLL", 20_000_000)
                .lowestBin("SHADOW_WARP_SCROLL", 30_000_000);
        for (String tier : List.of("FIRST", "SECOND", "THIRD", "FOURTH", "FIFTH")) {
            prices.lowestBin(tier + "_MASTER_STAR", 32_000_000);
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private SkyblockItem blade(String fields) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"HYPERION\"," + fields + "}"),
                "Hyperion", List.of("MYTHIC DUNGEON SWORD"), 1).orElseThrow();
    }

    private List<String> lines(SkyblockItem item, boolean shift) {
        return game.services().tooltips().lines(item, shift).stream().map(TooltipLine::text)
                .dropWhile(s -> !s.startsWith("Est. value:")).toList();
    }

    @Test
    void originalSummary() {
        var item = blade("""
                "rarity_upgrades":1,"hot_potato_count":12,"enchantments":{"ultimate_wise":5},
                "gems":{"COMBAT_0":"PERFECT","COMBAT_0_gem":"JASPER","SAPPHIRE_0":"FINE"}
                """);
        // Each part at its resale share: gems 90 and 50 %, recombobulator 80 %, books 60 %, ultimate 85 %.
        assertEquals(List.of("Est. value: 975.1M", "base 950M · gems 16.2M · recomb 5.6M · books 1.7M · ultimate 1.6M"),
                lines(item, false).subList(0, 2));
    }

    @Test
    void fullBladeAndLimits() {
        var item = blade("""
                "modifier":"withered","upgrade_level":10,"ability_scroll":["IMPLOSION_SCROLL",
                "WITHER_SHIELD_SCROLL","SHADOW_WARP_SCROLL"],"hot_potato_count":15,
                "enchantments":{"champion":10,"ultimate_wise":5},"gems":{"JASPER_0":"PERFECT"}
                """);
        var rows = lines(item, true);
        double total = 950_000_000 + 3_350_000 * .7 + 160_000_000 * .9 + 100_000 * .8 + 1_900_000 * .85
                + 5_800_000 * .6 + 18_000_000 * .9 + (2_400_000 + 250_000) * .6 + 60_000_000;
        assertEquals(total, MenuValue.lines(List.of(item), prices, catalog()).getFirst().value(), 1e-3);
        assertEquals("Est. value: 1.2B", rows.getFirst());
        // The three largest, and the summary's breakdown is not said again.
        assertEquals(List.of("Master stars (5 of 5): +144M",
                "Scrolls (Implosion Scroll, Wither Shield Scroll, Shadow Warp Scroll): +60M",
                "Gemstones (Perfect Jasper): +16.2M", "+5 more", "Cost to build: 1.2B"), rows.subList(1, 6));
        settings.set(ItemValue.ROWS, 20L);
        assertTrue(lines(item, true).containsAll(List.of("Potato books (10 hot, 5 fuming): +3.5M",
                "Stars (5 stars, Wither Essence): +2.3M", "Enchants (1, Champion I): +80k",
                "Ultimate Wise V (Ultimate enchant): +1.6M", "Reforge (Withered (Wither Blood), 250k to apply): +1.6M")));
        settings.set(ItemValue.ROWS, 2L);
        assertEquals("+6 more", lines(item, true).get(3));
        settings.set(ItemValue.BREAKDOWN, false);
        assertEquals(lines(item, false), lines(item, true));
        settings.set(ItemValue.STARS, false);
        assertTrue(lines(item, true).stream().noneMatch(row -> row.startsWith("Stars") || row.startsWith("Master")));
    }

    private ItemUpgrades catalog() {
        return game.kernel().services().get(ItemUpgrades.class);
    }

    @Test
    void cosmeticsAreOptionalAndExcluded() {
        prices.lowestBin("DYE", 10).lowestBin("SKIN", 20);
        var helm = ItemReader.read(ItemReader.parseJson("""
                {"id":"HELM","skin":"SKIN","dye_item":"DYE","rarity_upgrades":1}
                """), "Helmet", List.of("MYTHIC HELMET"), 1).orElseThrow();
        assertEquals(5_600_100, MenuValue.lines(List.of(helm), prices).getFirst().value());
        assertTrue(lines(helm, true).contains("Cosmetic: Dye, Skin 30 (not counted)"));
        settings.set(ItemValue.COSMETICS, false);
        assertTrue(lines(helm, true).stream().noneMatch(s -> s.startsWith("Cosmetic:")));
        assertTrue(lines(helm, true).contains("Recombobulator: +5.6M"));
    }

    @Test
    void cosmeticsAloneLeaveNormalHoverPlain() {
        var helm = ItemReader.read(ItemReader.parseJson("""
                {"id":"HELM","skin":"SKIN","dye_item":"DYE"}
                """), "Helmet", List.of("MYTHIC HELMET"), 1).orElseThrow();
        assertEquals(100, MenuValue.lines(List.of(helm), prices).getFirst().value());
        assertTrue(lines(helm, false).isEmpty());
        assertTrue(game.services().tooltips().lines(helm, true).stream()
                .anyMatch(line -> line.text().startsWith("Cosmetic:") && line.text().endsWith("(not counted)")));
        assertEquals("Lowest BIN", game.services().tooltips().priceCard(helm).orElseThrow().label());
    }

    @Test
    void missingOnlyAndPriceRefresh() {
        var item = blade("\"ability_scroll\":[\"ABSENT\"],\"enchantments\":{\"critical\":6}");
        assertEquals("Est. value: 950M+", lines(item, false).getFirst());
        assertTrue(game.services().tooltips().lines(item, true).contains(
                new TooltipLine("No price: 2 parts (Critical VI, Absent)", TooltipLine.RED)));
        settings.set(ItemValue.ROWS, 1L);
        assertTrue(lines(item, true).contains("No price: 2 parts (Critical VI, Absent)"));
        var card = game.services().tooltips().priceCard(item).orElseThrow();
        assertEquals("partial", card.tag());
        assertTrue(card.notes().contains("No price for 2 parts: Critical VI, Absent"), card.notes().toString());
        prices.lowestBin("ABSENT", 1_000_000).lowestBin("ENCHANTMENT_CRITICAL_6", 2_000_000);
        assertEquals("Est. value: 950M+", lines(item, true).getFirst());
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals("Est. value: 952.6M", lines(item, true).getFirst());
    }

    @Test
    void npcValuation() {
        game.prices().valuation(Valuation.NPC);
        var blade = blade("\"rarity_upgrades\":1");
        var display = new ValueBreakdown(prices, game.kernel().settings(), null);
        assertTrue(display.card(blade).isEmpty());
        assertEquals("NPC value: no price", display.lines(blade, true).getFirst().text());
        prices.npc("HYPERION", 300);
        display.refresh();
        var card = display.card(blade).orElseThrow();
        assertEquals("NPC", card.tag());
        assertEquals(300, card.coins());
        assertEquals(1, card.rows().size());
        assertEquals(card, game.services().tooltips().priceCard(blade).orElseThrow());
        var stack = ItemReader.read(ItemReader.parseJson("{\"id\":\"HYPERION\"}"), "Hyperion", List.of(), 3)
                .orElseThrow();
        assertEquals(900, game.services().tooltips().priceCard(stack).orElseThrow().coins());
    }
}
