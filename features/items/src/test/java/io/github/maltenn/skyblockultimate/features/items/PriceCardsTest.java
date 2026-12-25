package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
