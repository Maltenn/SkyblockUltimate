package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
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
        assertEquals(List.of("Est. value: 979.7M", "base 950M · gems 18M · recomb 7M · books 2.8M · ench 1.9M"),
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
        assertEquals(1_201_550_000, MenuValue.lines(List.of(item), prices, catalog()).getFirst().value());
        assertEquals("Est. value: 1.2B", rows.getFirst());
        assertEquals(List.of("Stars: 5 normal 3.4M · 5 master 160M", "3.4k Wither Essence 3.4M",
                "Enchants: 1 · 100k (Champion I)", "Ultimate: Ultimate Wise V 1.9M",
                "Books: 10 Hot, 5 Fuming 5.8M", "Gems: Perfect Jasper 18M",
                "Reforge: Withered (Wither Blood) 2.4M",
                "Scrolls: Implosion Scroll, Wither Shield Scroll, Shadow Warp Scroll 60M"), rows.subList(2, 10));
        settings.set(ItemValue.ROWS, 2L);
        assertEquals("+6 more", lines(item, true).get(4));
        settings.set(ItemValue.BREAKDOWN, false);
        assertEquals(lines(item, false), lines(item, true));
        settings.set(ItemValue.STARS, false);
        assertEquals("Est. value: 1B", lines(item, false).getFirst());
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
        assertEquals(7_000_100, MenuValue.lines(List.of(helm), prices).getFirst().value());
        assertTrue(lines(helm, true).contains("Cosmetic: Dye, Skin 30 (not counted)"));
        settings.set(ItemValue.COSMETICS, false);
        assertTrue(lines(helm, true).stream().noneMatch(s -> s.startsWith("Cosmetic:")));
        assertTrue(lines(helm, true).contains("Mods: Recombobulator 7M"));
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
    }

    @Test
    void missingOnlyAndPriceRefresh() {
        var item = blade("\"ability_scroll\":[\"ABSENT\"],\"enchantments\":{\"critical\":6}");
        assertEquals("Est. value: 950M+", lines(item, false).getFirst());
        assertTrue(game.services().tooltips().lines(item, true).contains(
                new TooltipLine("No price: 2 parts (Critical VI, Absent)", TooltipLine.RED)));
        settings.set(ItemValue.ROWS, 1L);
        assertEquals("No price: 2 parts (Critical VI, Absent)", lines(item, true).get(2));
        assertEquals("+2 more", lines(item, true).get(3));
        prices.lowestBin("ABSENT", 1_000_000).lowestBin("ENCHANTMENT_CRITICAL_6", 2_000_000);
        assertEquals("Est. value: 950M+", lines(item, true).getFirst());
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals("Est. value: 953M", lines(item, true).getFirst());
    }
}
