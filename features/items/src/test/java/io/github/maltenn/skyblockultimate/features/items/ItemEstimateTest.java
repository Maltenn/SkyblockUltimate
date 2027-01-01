package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.estimate.ValueWeights;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.item.CatalogItemUpgrades;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The fixtures of docs/design/overhaul/estimated-value.md, with its December 2026 prices. */
class ItemEstimateTest {
    private final FixedPrices prices = new FixedPrices()
            .cleanBin("HYPERION", 1_020_000_000, 18)
            .bazaar("RECOMBOBULATOR_3000", 7_600_000, 7_000_000)
            .bazaar("HOT_POTATO_BOOK", 120_000, 100_000).bazaar("FUMING_POTATO_BOOK", 1_600_000, 1_500_000)
            .bazaar("PERFECT_SAPPHIRE_GEM", 16_500_000, 16_000_000)
            .lowestBin("THE_ART_OF_WAR", 18_000_000)
            .name("WITHER_BLOOD", "Wither Blood").bazaar("WITHER_BLOOD", 2_400_000, 2_000_000)
            .bazaar("ESSENCE_WITHER", 9_400_000 / 3350.0, 1)
            .bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 10_000_000, 9_000_000)
            .bazaar("ENCHANTMENT_SHARPNESS_7", 86_000_000, 80_000_000);

    ItemEstimateTest() {
        for (String star : List.of("FIRST", "SECOND", "THIRD", "FOURTH", "FIFTH")) {
            prices.bazaar(star + "_MASTER_STAR", 32_000_000, 30_000_000);
        }
    }

    private static final String MAXED = """
            {"id":"HYPERION","rarity_upgrades":1,"upgrade_level":10,"hot_potato_count":15,"art_of_war_count":1,
            "modifier":"withered","gems":{"SAPPHIRE_0":"PERFECT","COMBAT_0":"PERFECT","COMBAT_0_gem":"SAPPHIRE"},
            "enchantments":{"ultimate_wise":5,"sharpness":7,"telekinesis":1}%s}""";

    private static SkyblockItem item(String json, String type, String... lore) {
        var lines = new java.util.ArrayList<>(List.of(lore));
        lines.add(type);
        return ItemReader.read(ItemReader.parseJson(json), "Item", lines, 1).orElseThrow();
    }

    private ItemEstimate estimate(SkyblockItem item) throws Exception {
        return ItemEstimate.of(item, prices, StarPartsTest.catalog()).orElseThrow();
    }

    @Test
    void cleanHyperionHasNoEstimate() throws Exception {
        var clean = estimate(item("{\"id\":\"HYPERION\"}", "LEGENDARY DUNGEON SWORD"));
        assertEquals(1_020_000_000, clean.total());
        assertFalse(clean.upgraded());
        assertTrue(clean.card(true).isEmpty());
        assertTrue(clean.rough().isEmpty());
    }

    @Test
    void maxedHyperion() throws Exception {
        var maxed = estimate(item(MAXED.formatted(""), "MYTHIC DUNGEON SWORD"));
        // The document's example, with the enchantments split: 86M at 80 % and the ultimate's 10M at 85 %,
        // plus the 250k Withered costs to apply at 60 %.
        assertEquals(1_300_920_000 + 10_000_000 * .05 + 150_000, maxed.total(), 1e-3);
        assertEquals(1_355_850_000, maxed.raw(), 1e-3);
        assertEquals(List.of(6_080_000L, 6_580_000L, 144_000_000L, 68_800_000L, 8_500_000L, 5_520_000L, 29_700_000L,
                1_590_000L, 10_800_000L), maxed.lines().stream().map(line -> Math.round(line.coins())).toList());
        assertTrue(maxed.rough().isEmpty(), maxed.rough().toString());
        PriceCard card = maxed.card(true).orElseThrow();
        assertEquals("Est. value", card.label());
        assertEquals("Clean Hyperion", card.rows().getFirst().label());
        assertEquals("Lowest BIN, 18 listed", card.rows().getFirst().detail());
        assertEquals("2 Perfect Sapphire", card.rows().get(7).detail());
        assertEquals("Cost to build", card.quiet().getFirst().label());
        assertEquals(card.coins(), card.rows().stream().mapToDouble(PriceCard.Row::coins).sum(), 1);
    }

    @Test
    void scrollsCountInFullAndOncePerKind() throws Exception {
        prices.lowestBin("IMPLOSION_SCROLL", 250e6).lowestBin("WITHER_SHIELD_SCROLL", 240e6).lowestBin("SHADOW_WARP_SCROLL", 230e6);
        var scrolled = estimate(item(MAXED.formatted(",\"ability_scroll\":[\"IMPLOSION_SCROLL\","
                + "\"WITHER_SHIELD_SCROLL\",\"SHADOW_WARP_SCROLL\",\"IMPLOSION_SCROLL\"]"), "MYTHIC DUNGEON SWORD"));
        assertEquals(720e6, scrolled.lines().stream().filter(l -> l.key().equals("scrolls")).findFirst().orElseThrow().coins());
        assertTrue(scrolled.rough().isEmpty());
        prices.lowestBin("IMPLOSION_SCROLL", 900e6);
        assertEquals(List.of("most of the value is upgrades"), estimate(item(MAXED.formatted(
                ",\"ability_scroll\":[\"IMPLOSION_SCROLL\"]"), "MYTHIC DUNGEON SWORD")).rough());
    }

    private static ItemUpgrades slots(String slots) throws Exception {
        var catalog = ItemCatalog.parse(("{\"items\":[{\"id\":\"HYPERION\",\"material\":\"IRON_SWORD\",\"gemstone_slots\":"
                + slots + "}]}").getBytes(StandardCharsets.UTF_8));
        return new CatalogItemUpgrades(() -> catalog);
    }

    /** Costs as NEU gemstonecosts.json lists them for the Hyperion; unlocked_slots as in Skyblocker ItemUtilsTest. */
    private static final String HYPERION_SLOTS = """
            [{"slot_type":"SAPPHIRE","costs":[{"type":"COINS","coins":250000},
              {"type":"ITEM","item_id":"FLAWLESS_SAPPHIRE_GEM","amount":4}]},
             {"slot_type":"COMBAT","costs":[{"type":"COINS","coins":250000},
              {"type":"ITEM","item_id":"FLAWLESS_JASPER_GEM","amount":1},
              {"type":"ITEM","item_id":"FLAWLESS_SAPPHIRE_GEM","amount":1},
              {"type":"ITEM","item_id":"FLAWLESS_RUBY_GEM","amount":1},
              {"type":"ITEM","item_id":"FLAWLESS_AMETHYST_GEM","amount":1}]},{"slot_type":"AMBER"}]""";

    @Test
    void unlockedGemSlotsCountWhatUnlockingCost() throws Exception {
        for (String gem : List.of("JASPER", "SAPPHIRE", "RUBY")) prices.bazaar("FLAWLESS_" + gem + "_GEM", 1e6, 9e5);
        var catalog = slots(HYPERION_SLOTS);
        var one = ItemEstimate.of(item("{\"id\":\"HYPERION\",\"gems\":{\"unlocked_slots\":[\"SAPPHIRE_0\",\"SAPPHIRE_0\",\"AMBER_0\"]}}",
                "LEGENDARY DUNGEON SWORD"), prices, catalog).orElseThrow();
        assertEquals(List.of(new ItemEstimate.Line("slots", "Gem slots", "Sapphire", 4_250_000 * .6, 4_250_000)), one.lines());
        assertFalse(one.partial());
        assertEquals(List.of(new PriceCard.Row("Cost to build", "", one.raw(), false), new PriceCard.Row("Coins", "gem slots", 250_000, false),
                new PriceCard.Row("4 Flawless Sapphire Gem", "gem slots", 4e6, false)), one.card(true).orElseThrow().quiet());
        var both = item("{\"id\":\"HYPERION\",\"gems\":{\"SAPPHIRE_0\":\"PERFECT\",\"unlocked_slots\":[\"SAPPHIRE_0\",\"COMBAT_0\"]}}",
                "LEGENDARY DUNGEON SWORD");
        var two = ItemEstimate.of(both, prices, catalog).orElseThrow();
        assertEquals("Sapphire, Combat", two.lines().getLast().detail());
        assertEquals(500_000 + 7e6, two.lines().getLast().raw());
        assertEquals(List.of("Flawless Amethyst Gem"), two.missing());
        // Stars off keeps the slots.
        assertEquals(two, ItemEstimate.of(both, prices, ItemValue.counted(catalog, false)).orElseThrow());
        assertTrue(FairPrice.upgraded(item("{\"id\":\"HYPERION\",\"gems\":{\"unlocked_slots\":[\"COMBAT_0\"]}}", "LEGENDARY DUNGEON SWORD")));
    }

    @Test
    void lockedAndUnlistedGemSlotsAddNothing() throws Exception {
        var catalog = slots(HYPERION_SLOTS);
        // A gem alone does not prove a paid unlock: old items kept their open slots.
        var old = ItemEstimate.of(item("{\"id\":\"HYPERION\",\"gems\":{\"SAPPHIRE_0\":\"PERFECT\"}}", "LEGENDARY DUNGEON SWORD"),
                prices, catalog).orElseThrow();
        assertEquals(List.of("gems"), old.lines().stream().map(ItemEstimate.Line::key).toList());
        var unlocked = item("{\"id\":\"HYPERION\",\"gems\":{\"unlocked_slots\":[\"TOPAZ_1\"]}}", "LEGENDARY DUNGEON SWORD");
        assertFalse(ItemEstimate.of(unlocked, prices, slots("[]")).orElseThrow().upgraded());
        assertEquals(List.of("Topaz gem slot"), ItemEstimate.of(unlocked, prices, catalog).orElseThrow().missing());
    }

    @Test
    void unfilteredBaseIsNamedAndRough() throws Exception {
        prices.lowestBin("NECRON", 60e6);
        var plate = estimate(item("{\"id\":\"NECRON\",\"gems\":{\"JASPER_0\":\"FINE\",\"AMETHYST_0\":\"FLAWLESS\"}}",
                "LEGENDARY DUNGEON CHESTPLATE"));
        assertEquals("Lowest BIN of any copy", plate.base().source());
        assertEquals("Necron", plate.base().name());
        assertTrue(plate.rough().contains("the base price can include upgrades"));
        assertEquals(List.of("Flawless Amethyst", "Fine Jasper"), plate.missing());
        prices.bazaar("FINE_JASPER_GEM", 1000, 900).bazaar("FLAWLESS_AMETHYST_GEM", 1e6, 9e5);
        var priced = estimate(item("{\"id\":\"NECRON\",\"gems\":{\"JASPER_0\":\"FINE\",\"AMETHYST_0\":\"FLAWLESS\"}}",
                "LEGENDARY DUNGEON CHESTPLATE"));
        assertEquals(60e6 + 500 + 900_000, priced.total(), 1e-6);
        assertEquals("rough", priced.card(true).orElseThrow().tag());
    }

    @Test
    void baseFallsBackToAveragesAndThenNothing() throws Exception {
        var drill = item("{\"id\":\"DRILL\",\"drill_part_engine\":\"ENGINE\",\"drill_part_fuel_tank\":\"TANK\"}", "LEGENDARY DRILL");
        prices.lowestBin("ENGINE", 100e6).lowestBin("TANK", 10e6);
        assertTrue(ItemEstimate.of(drill, prices, null).isEmpty());
        prices.averageBin("DRILL", 500e6, 490e6);
        var value = ItemEstimate.of(drill, prices, null).orElseThrow();
        assertEquals("1 day average BIN", value.base().source());
        assertEquals(500e6 + 99e6, value.total(), 1e-3);
        assertEquals("Engine, Tank", value.lines().getFirst().detail());
    }

    @Test
    void standInPricesAreShown() throws Exception {
        prices.averageBin("ENCHANTMENT_CRITICAL_7", 5e6, 4e6);
        var value = estimate(item("{\"id\":\"HYPERION\",\"enchantments\":{\"critical\":7}}", "LEGENDARY DUNGEON SWORD"));
        assertEquals(List.of("Critical VII: 1 day average price"), value.substitutes());
        assertTrue(value.rough().contains("stand-in prices used"));
        assertTrue(value.notes().contains("Critical VII: 1 day average price"));
    }

    @Test
    void recombobulatedAccessoryAndSkin() throws Exception {
        prices.cleanBin("WOLF_PAW", 2_450_000, 2).lowestBin("SKIN", 5e6);
        var value = estimate(item("{\"id\":\"WOLF_PAW\",\"rarity_upgrades\":1,\"skin\":\"SKIN\"}", "EPIC ACCESSORY"));
        assertEquals(2_450_000 + 6_080_000, value.total(), 1e-6);
        assertEquals(List.of("few clean copies listed", "most of the value is upgrades"), value.rough());
        assertTrue(value.notes().contains("Excludes skin"));
        assertEquals("not counted", value.card(true).orElseThrow().quiet().getLast().detail());
        assertEquals(1, value.card(false).orElseThrow().quiet().size());
    }

    @Test
    void nothingForSoulboundItemsBooksAndPets() {
        var upgrade = "\"rarity_upgrades\":1}";
        assertTrue(ItemEstimate.of(item("{\"id\":\"HYPERION\"," + upgrade, "MYTHIC DUNGEON SWORD", "* Co-op Soulbound *"),
                prices, null).isEmpty());
        prices.lowestBin("ENCHANTMENT_SHARPNESS_7", 9);
        assertTrue(ItemEstimate.of(item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"sharpness\":7}}", "EPIC"),
                prices, null).isEmpty());
    }

    @Test
    void weightsFile() {
        var weights = ValueWeights.load();
        assertEquals(0, weights.skipped());
        assertEquals(.85, weights.share("ultimate"));
        assertEquals(.6, weights.share("something new"));
        assertEquals(1, weights.freeLevel("HYPERION", "telekinesis"));
        assertEquals(6, weights.freeLevel("stonk_pickaxe", "EFFICIENCY"));
        // Every Advanced Gardening Hoe is made with Replenish.
        assertEquals(1, weights.freeLevel("ADVANCED_GARDENING_HOE", "replenish"));
        assertEquals(5, weights.freeLevel("DRAGON_SHORTBOW", "aiming"));
        assertEquals(3, ValueWeights.parse(List.of("weight\tx\t2", "free\tA\tb\tc", "other")).skipped());
    }
}
