package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceCardsTest {
    private final FixedPrices prices = new FixedPrices();
    private Settings settings;
    private PriceCards cards;
    private Instant now = Instant.EPOCH;

    @BeforeEach
    void start(@TempDir Path folder) throws Exception {
        settings = ReplayHarness.withServices(folder, InstantSource.system()).kernel().services().get(Settings.class);
        cards = new PriceCards(prices, settings, () -> now);
    }

    private static SkyblockItem item(String json, int count) {
        return ItemReader.read(ItemReader.parseJson(json), "Item", List.of(), count).orElseThrow();
    }

    private static List<String> rows(PriceCard card) {
        return card.rows().stream().map(row -> row.label() + " " + Math.round(row.coins())).toList();
    }

    @Test
    void bazaarStack() {
        prices.bazaar("WHEAT", 6, 4).npc("WHEAT", 1);
        var card = cards.card(item("{\"id\":\"WHEAT\"}", 64)).orElseThrow();
        assertEquals("Sell offer", card.label());
        assertEquals(384, card.coins());
        assertEquals("×64", card.tag());
        assertEquals(List.of("Each 6", "Insta-sell 256", "NPC sell 64"), rows(card));
        settings.set(PriceTooltips.STACK, false);
        cards.refresh();
        assertEquals(6, cards.card(item("{\"id\":\"WHEAT\"}", 64)).orElseThrow().coins());
    }

    @Test
    void binNpcAndNothing() {
        prices.lowestBin("WOLF", 100).averageBin("WOLF", 110, 120);
        assertEquals(List.of("1 day average 110", "3 day average 120"), rows(cards.card(item("{\"id\":\"WOLF\"}", 1)).orElseThrow()));
        prices.npc("DIRT", 1);
        assertEquals("NPC sell", cards.card(item("{\"id\":\"DIRT\"}", 1)).orElseThrow().label());
        assertTrue(cards.card(item("{\"id\":\"UNKNOWN\"}", 1)).isEmpty());
    }

    /** Live menus dress buttons as items: "Loadout 1" carries a helmet's id, a skill page shows "Wheat XXIII". */
    @Test
    void menuButtonsDressedAsItemsHaveNoPrice() {
        prices.name("WHEAT", "Wheat").bazaar("WHEAT", 6, 4);
        for (String name : List.of("Wheat XXIII", "Loadout 1", "Plot - 9")) {
            var button = ItemReader.read(ItemReader.parseJson("{\"id\":\"WHEAT\"}"), name, List.of("Click to view!"), 1).orElseThrow();
            assertTrue(cards.card(button).isEmpty(), name);
            assertEquals(List.of(), PriceTooltips.lines(button, prices, settings), name);
        }
        for (String name : List.of("Wheat", "Wheat x64")) {
            var product = ItemReader.read(ItemReader.parseJson("{\"id\":\"WHEAT\"}"), name, List.of(), 1).orElseThrow();
            assertEquals(6, cards.card(product).orElseThrow().coins(), name);
        }
        var renamed = ItemReader.read(ItemReader.parseJson("{\"id\":\"WHEAT\"}"), "Renamed", List.of("COMMON"), 1).orElseThrow();
        assertEquals(6, cards.card(renamed).orElseThrow().coins(), "a real item says its rarity");
    }

    /** Goods the Bazaar shows without a rarity line, under another name than the item list has for their id. */
    @Test
    void goodsNamedOtherwiseKeepTheirPrice() {
        prices.name("ENCHANTED_BOOK", "Enchanted Book").bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 90, 80);
        var book = ItemReader.read(ItemReader.parseJson("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"ultimate_wise\":5}}"),
                "Ultimate Wise V", List.of("Common commodity"), 1).orElseThrow();
        assertEquals(90, cards.card(book).orElseThrow().coins());
        assertFalse(PriceTooltips.lines(book, prices, settings).isEmpty());
        prices.name("WHEAT", "Wheat").bazaar("WHEAT", 6, 4);
        for (String name : List.of("BUY Wheat", "SELL Wheat")) {
            var order = ItemReader.read(ItemReader.parseJson("{\"id\":\"WHEAT\"}"), name,
                    List.of("Order amount: 64x", "Price per unit: 5 coins"), 1).orElseThrow();
            assertEquals(6, cards.card(order).orElseThrow().coins(), name);
        }
        prices.name("ROUGH_JADE_GEM", "\uE053 Rough Jade Gemstone").bazaar("ROUGH_JADE_GEM", 14, 2);
        for (String name : List.of("Rough Jade Gemstone", "\u2618 Rough Jade Gemstone")) {
            var gem = ItemReader.read(ItemReader.parseJson("{\"id\":\"ROUGH_JADE_GEM\"}"), name, List.of(), 1).orElseThrow();
            assertEquals(14, cards.card(gem).orElseThrow().coins(), name);
        }
    }

    @Test
    void oldAuctionPricesSaySo() {
        prices.lowestBin("WOLF", 100).binUpdated(Instant.EPOCH).npc("DIRT", 1);
        now = Instant.EPOCH.plusSeconds(3_599);
        assertEquals(List.of(), cards.card(item("{\"id\":\"WOLF\"}", 1)).orElseThrow().notes());
        now = Instant.EPOCH.plusSeconds(5 * 3_600);
        cards.refresh();
        assertEquals(List.of("Auction prices 5h old"), cards.card(item("{\"id\":\"WOLF\"}", 1)).orElseThrow().notes());
        assertEquals(List.of(), cards.card(item("{\"id\":\"DIRT\"}", 1)).orElseThrow().notes());
    }

    @Test
    void petSkinIsItsOwnRow() {
        prices.lowestBin("GOLDEN_DRAGON;4", 1_040).lowestBin("PET_SKIN_PLUSHIE", 310);
        var card = cards.card(item("{\"id\":\"PET\",\"petInfo\":\"{\\\"type\\\":\\\"GOLDEN_DRAGON\\\",\\\"tier\\\":"
                + "\\\"LEGENDARY\\\",\\\"skin\\\":\\\"PLUSHIE\\\"}\"}", 1)).orElseThrow();
        assertEquals(1_040, card.coins());
        assertEquals(List.of("Skin 310"), rows(card));
        assertEquals(List.of("Price for any level"), card.notes());
    }

    @Test
    void newYearCakesHaveThePriceOfTheirYear() {
        prices.lowestBin("NEW_YEAR_CAKE", 2_000_000).lowestBin("NEW_YEAR_CAKE;441", 9_000_000);
        var old = item("{\"id\":\"NEW_YEAR_CAKE\",\"new_years_cake\":441}", 1);
        var card = cards.card(old).orElseThrow();
        assertEquals(9_000_000, card.coins());
        assertFalse(card.notes().contains("Price for any year"));
        assertEquals(9_000_000, prices.value(old).orElseThrow());
        assertEquals(9_000_000, ItemValue.estimate(old, prices, null).orElseThrow());
        assertEquals(9_000_000, FairPrice.Market.read(old, prices, prices.value(old)).lowest());

        // Nobody sells that year: the price of any cake, and it says so.
        var unlisted = cards.card(item("{\"id\":\"NEW_YEAR_CAKE\",\"new_years_cake\":12}", 1)).orElseThrow();
        assertEquals(2_000_000, unlisted.coins());
        assertTrue(unlisted.notes().contains("Price for any year"));
    }

    @Test
    void petsWithASkinHaveThePriceOfThatSkin() {
        prices.lowestBin("LION;4", 5_000_000).lowestBin("LION;4@LION_WHITE", 80_000_000).lowestBin("PET_SKIN_LION_BLACK", 7);
        String pet = "{\"id\":\"PET\",\"petInfo\":\"{\\\"type\\\":\\\"LION\\\",\\\"tier\\\":\\\"LEGENDARY\\\",\\\"exp\\\":0%s}\"}";
        var white = cards.card(item(pet.replace("%s", ",\\\"skin\\\":\\\"LION_WHITE\\\""), 1)).orElseThrow();
        assertEquals(80_000_000, white.coins());
        assertEquals(List.of("Price with this skin, any level"), white.notes());
        var black = cards.card(item(pet.replace("%s", ",\\\"skin\\\":\\\"LION_BLACK\\\""), 1)).orElseThrow();
        assertEquals(5_000_000, black.coins());
        assertEquals(List.of("Skin 7"), rows(black));
        assertEquals(5_000_000, cards.card(item(pet.replace("%s", ""), 1)).orElseThrow().coins());
    }

    private static SkyblockItem lion(double exp, String skin) {
        return item("{\"id\":\"PET\",\"petInfo\":\"{\\\"type\\\":\\\"LION\\\",\\\"tier\\\":\\\"LEGENDARY\\\",\\\"exp\\\":"
                + (long) exp + (skin.isEmpty() ? "" : ",\\\"skin\\\":\\\"" + skin + "\\\"") + "}\"}", 1);
    }

    /** A level 1 Lion costs a fraction of a level 100 one: real lists of 2026-12-30 differ by 2.75 times for half of all pets. */
    @Test
    void trainedPetsHaveThePriceOfATrainedOne() {
        prices.lowestBin("LION;4", 5_000_000).lowestBin("LION;4+100", 20_000_000)
                .lowestBin("LION;4@LION_WHITE", 15_000_000).lowestBin("LION;4@LION_WHITE+100", 90_000_000);
        var trained = cards.card(lion(30_000_000, "")).orElseThrow();
        assertEquals(20_000_000, trained.coins());
        assertEquals(List.of("Price for level 100 or higher"), trained.notes());
        assertEquals(20_000_000, prices.value(lion(30_000_000, "")).orElseThrow());
        assertEquals(5_000_000, prices.value(lion(1_000, "")).orElseThrow());
        var white = cards.card(lion(30_000_000, "LION_WHITE")).orElseThrow();
        assertEquals(90_000_000, white.coins());
        assertEquals(List.of("Price with this skin, level 100 or higher"), white.notes());
        assertEquals(20_000_000, prices.value(lion(30_000_000, "LION_BLACK")).orElseThrow());
        assertEquals(List.of("Item 20000000", "Item 5000000"), MenuValue.lines(List.of(lion(0, ""), lion(30_000_000, "")), prices)
                .stream().map(line -> line.name() + " " + Math.round(line.value())).toList());
    }

    /** The only plain Giant Cleaver stood at 250M on 2026-12-30, any other from 6.7M. */
    @Test
    void oneSellersDreamOfACleanCopyIsNoValue() {
        prices.lowestBin("GIANT_CLEAVER", 6_700_000).averageBin("GIANT_CLEAVER", 6_500_000, 6_500_000)
                .cleanBin("GIANT_CLEAVER", 250_000_000, 1);
        assertEquals(6_700_000, ItemValue.estimate(item("{\"id\":\"GIANT_CLEAVER\"}", 1), prices, null).orElseThrow());
        assertTrue(CraftCost.sale(prices, 125, 0, "GIANT_CLEAVER", 1) < 6_700_000);
        prices.cleanBin("GIANT_CLEAVER", 9_000_000, 4);
        assertEquals(9_000_000, ItemValue.estimate(item("{\"id\":\"GIANT_CLEAVER\"}", 1), prices, null).orElseThrow());
    }

    /** The last ordinary Bait Ring was sold: only one for 300M was left on 2026-12-30, usually they cost 460k. */
    @Test
    void oneSellersDreamIsNoValue() {
        prices.lowestBin("BAIT_RING", 300_000_000).averageBin("BAIT_RING", 460_000, 450_000);
        var ring = item("{\"id\":\"BAIT_RING\"}", 1);
        assertEquals(460_000, prices.value(ring).orElseThrow());
        assertEquals(460_000, prices.worthOf("BAIT_RING").orElseThrow());
        assertEquals(460_000, ItemValue.estimate(ring, prices, null).orElseThrow());
        // The tooltip row says what it is: the lowest BIN, with the usual prices beside it.
        assertEquals(300_000_000, cards.card(ring).orElseThrow().coins());
        // A price that only went up by half is believed.
        prices.lowestBin("BAIT_RING", 700_000);
        assertEquals(700_000, prices.value(ring).orElseThrow());
    }
}
