package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VisitorValueTest {
    private static final VisitorQuote.Fees FREE = new VisitorQuote.Fees(0, 0);
    @TempDir Path folder;
    private ReplayHarness harness;
    private Values values;
    private SkyblockState state;
    private Settings settings;
    private final List<Map<String, Object>> offers = new ArrayList<>();
    private final List<Map<String, Object>> rare = new ArrayList<>();

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.prices().name("HAY", "Enchanted Hay Bale").bazaar("HAY", 10, 6)
                .name("FLOUR", "Fine Flour").bazaar("FLOUR", 900, 300)
                .bazaar("ENCHANTMENT_DEDICATION_1", 900, 200).npc("LARGE_WALNUT", 4500);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "garden", null));
        values = harness.kernel().services().get(Values.class);
        state = harness.kernel().services().get(SkyblockState.class);
        settings = harness.kernel().services().get(Settings.class);
        settings.set(BazaarTax.SETTING, 0L);
        harness.services().triggers().listen(Id.of("garden.visitor_offer"), offers::add);
        harness.services().triggers().listen(Id.of("garden.visitor_rare_reward"), rare::add);
    }

    private void show(String name, String... lines) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(name), 54));
        harness.accept(new Facts.MenuContents(1, List.of(new SlotItem(43, "minecraft:clay", null, 1,
                GameText.of("Accept Offer"), List.of(lines).stream().map(GameText::of).toList()))));
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void spacemanFooterIsNotAReward() {
        show("Spaceman", "Items Required:", " Enchanted Sugar Cane x9,639", "", "Rewards:",
                " +100k Farming XP", " +75 Garden Experience", " +150 Copper ❤", " Space Helmet",
                " Visitors' Gratitude ❤", " Astronaut Minion Skin ❤", "", "Missing items!",
                "This visitor accepts any quantity of", "the required items until you've given", "the full amount!");
        var offer = VisitorOffer.read(state.menu().orElseThrow(), "").orElseThrow();
        assertEquals(9639, offer.requests().getFirst().count());
        assertEquals(150, offer.brass());
        assertEquals(List.of("Space Helmet", "Visitors' Gratitude", "Astronaut Minion Skin"),
                offer.rewards().stream().map(VisitorOffer.Item::name).toList());
    }

    @Test
    void separatesItemsFromExperienceAndBits() {
        show("Jacob", "Items Required:", " Enchanted Hay Bale x28", "Rewards:", " +7.2k Farming XP",
                " +15 Garden Experience", " +23 Copper", " +10 Bits", " Jacob's Ticket", " Flowering Bouquet",
                "Click to give!");
        var offer = VisitorOffer.read(state.menu().orElseThrow(), "").orElseThrow();
        assertEquals(28, offer.requests().getFirst().count());
        assertEquals(23, offer.brass());
        assertEquals(2, offer.rewards().size());
    }

    @Test
    void scalesCompactAmountsWithoutRounding() {
        show("Jacob", "Items Required:", "1.5k Wheat", "Rewards:", "+1.2M Copper", "+2x Gold Essence");
        var offer = VisitorOffer.read(state.menu().orElseThrow(), "").orElseThrow();
        assertEquals(1500, offer.requests().getFirst().count());
        assertEquals(1200000, offer.brass());
        assertEquals(2, offer.rewards().getFirst().count());
        show("Jacob", "Items Required:", "Wheat x1.5", "Rewards:", "+12 Copper");
        assertTrue(VisitorOffer.read(state.menu().orElseThrow(), "").isEmpty());
    }

    private Size panel() {
        return harness.services().menuPanels().update(new MenuContents(state.menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    @Test
    void signedQuoteAndCharmedBrassFromBestPricedPurchase() {
        show("Sam (Charmed)", "Offer", "ITEMS REQUIRED", " Enchanted Hay Bale x2,240 (Missing)", "",
                "REWARDS:", "+5k Farming XP", "+15 Garden Experience", "+5 Bits", "+150 Brass ❤",
                "+2x Fine Flour", "", "Click to accept!");
        var menu = state.menu().orElseThrow();
        assertTrue(VisitorOffer.read(menu, "").orElseThrow().requests().getFirst().missing());
        assertEquals("Large Walnut", VisitorQuote.best(harness.prices(), FREE).orElseThrow().item());
        assertEquals(30, values.get(VisitorValue.RATE).orElseThrow());
        assertEquals(5100, values.get(VisitorValue.REWARD).orElseThrow());
        assertEquals(-17300, values.get(VisitorValue.PROFIT).orElseThrow());
        assertEquals(List.of(Map.of("name", "Sam", "brass", 150L, "cost", 22400d, "profit", -17300d)), offers);
        assertTrue(panel().height() > 0);
        var overlays = harness.services().slotOverlays();
        assertEquals(0x60FF5555, overlays.iconDecoration("Accept Offer", menu.items().getFirst().lore(),
                state.menu()).orElseThrow().highlight().orElseThrow());
        assertTrue(overlays.iconDecoration("Refuse", List.of(), state.menu()).isEmpty());
        settings.set(VisitorValue.PRICE_SOURCE, "order");
        assertEquals(13440, values.get(VisitorValue.COST).orElseThrow());
        assertEquals(-8340, values.get(VisitorValue.TOTAL).orElseThrow());
        assertEquals(1, offers.size());
    }

    @Test
    void lastOfferPerVisitorAndPriceBasedRareAlert() {
        harness.prices().name("NEW", "New Drop").npc("NEW", 1_000_000);
        show("Jacob", "Items Required:", "Enchanted Hay Bale", "Rewards:", "+1,200 Copper", "+New Drop");
        assertEquals(1200, values.get(VisitorValue.BRASS).orElseThrow());
        assertEquals(List.of(Map.of("name", "Jacob", "item", "New Drop", "value", 1_000_000d)), rare);
        harness.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(VisitorValue.PROFIT).isEmpty());
        assertEquals(1_035_990, values.get(VisitorValue.TOTAL).orElseThrow());
        show("Sam", "Items Required", "Enchanted Hay Bale x4", "Rewards", "+1 Brass");
        assertEquals(1_035_980, values.get(VisitorValue.TOTAL).orElseThrow());
        show("Jacob", "Items Required", "Enchanted Hay Bale", "Rewards", "+Fine Flour x2");
        assertEquals(580, values.get(VisitorValue.TOTAL).orElseThrow());
        settings.set(VisitorValue.RARE_MIN, 600L);
        assertEquals(2, rare.size());
    }

    @Test
    void unknownPriceClearsTotalsUntilRefresh() {
        show("Sam", "Items Required:", "Enchanted Hay Bale", "Rewards:", "+Fine Flour", "+Unknown");
        assertTrue(panel().height() > 0);
        assertTrue(values.get(VisitorValue.REWARD).isEmpty());
        assertTrue(values.get(VisitorValue.PROFIT).isEmpty());
        assertTrue(values.get(VisitorValue.TOTAL).isEmpty());
        assertTrue(offers.isEmpty());
        assertTrue(harness.services().slotOverlays().iconDecoration("Accept", List.of(), state.menu()).isEmpty());
        harness.prices().name("UNKNOWN", "Unknown").npc("UNKNOWN", 1);
        harness.kernel().events().post(new PricesUpdated(PricesUpdated.Source.NPC));
        assertEquals(291, values.get(VisitorValue.PROFIT).orElseThrow());
        assertEquals(1, offers.size());
        show("Sam", "Items Required:", "Unknown", "Rewards:", "+Fine Flour");
        assertTrue(values.get(VisitorValue.COST).isEmpty(), "NPC value is not a Bazaar cost");
        assertTrue(values.get(VisitorValue.TOTAL).isEmpty());
    }

    @Test
    void identifiesVisitorFromHeadAndRespectsHighlightSwitch() {
        harness.accept(new Facts.MenuOpened(1, GameText.of("Visitor"), 54));
        harness.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(7, "minecraft:player_head", null, 1, GameText.of("Anita ❤"),
                        List.of(GameText.of("Times Visited: 9"))),
                new SlotItem(22, "minecraft:clay", null, 1, GameText.of("Accept Offer"),
                        List.of(GameText.of("Items Required:"), GameText.of("Enchanted Hay Bale"),
                                GameText.of("Rewards:"), GameText.of("+2 Brass"))))));
        assertEquals("Anita", offers.getFirst().get("name"));
        var overlays = harness.services().slotOverlays();
        assertEquals(0x6055FF55, overlays.iconDecoration("Accept Offer", List.of(), state.menu())
                .orElseThrow().highlight().orElseThrow());
        settings.set(VisitorValue.HIGHLIGHT, false);
        show("Jacob", "Items Required:", "Enchanted Hay Bale", "Rewards:", "+2 Brass");
        assertTrue(overlays.iconDecoration("Accept Offer", List.of(), state.menu()).isEmpty());
    }

    @Test
    void noQuotedExchangeLeavesBrassUnpriced() {
        harness.prices().bazaar("ENCHANTMENT_DEDICATION_1", 900, 0).npc("LARGE_WALNUT", 0);
        show("Sam", "Items Required:", "Fine Flour", "Rewards:", "+30 Brass");
        assertEquals(30, values.get(VisitorValue.BRASS).orElseThrow());
        assertTrue(values.get(VisitorValue.RATE).isEmpty());
        assertTrue(values.get(VisitorValue.PROFIT).isEmpty());
    }

    @Test
    void unrelatedMenuAndTruncatedOfferAreIgnored() {
        show("Desk", "Rewards:", "+50 Brass");
        assertEquals(Size.ZERO, panel());
        show("Desk", "Items Required:", "Fine Flour");
        assertTrue(offers.isEmpty());
        assertTrue(values.get(VisitorValue.COST).isEmpty());
    }

    @Test
    void npcValuation() {
        harness.prices().valuation(Valuation.NPC);
        show("Jacob", "Items Required", "Enchanted Hay Bale", "Rewards", "+Fine Flour x2");
        assertTrue(values.get(VisitorValue.REWARD).isEmpty());
        harness.prices().npc("FLOUR", 20).npc("HAY", 4);
        var offer = VisitorOffer.read(state.menu().orElseThrow(), "").orElseThrow();
        var quote = VisitorQuote.price(offer, harness.prices(), false, Optional.empty(), FREE);
        assertEquals(40, quote.rewardValue().orElseThrow());
        assertEquals(4, quote.cost().orElseThrow(), "the own harvest, not the Bazaar an Ironman cannot use");
        assertTrue(quote.panel(offer, Optional.empty(), false, 0).toString().contains("NPC"));
    }

    /** SkyMart prices of 2026-12-27. The best purchase differs once the fees of selling it are off. */
    @Test
    void rewardsCountAfterTheFeesOfSellingThem() {
        settings.set(BazaarTax.SETTING, 125L);
        harness.prices().npc("LARGE_WALNUT", 0).lowestBin("YELLOW_BANDANA", 300_000)
                .bazaar("CROPSHOT_GARDEN_CHIP", 611_000, 500_000);
        show("Sam", "Items Required:", " Enchanted Hay Bale x2,240", "Rewards:", " +100 Copper", " Fine Flour x10");
        assertEquals(990, values.get(VisitorValue.RATE).orElseThrow(), 1e-6);
        assertEquals(99_000 + 2_962.5, values.get(VisitorValue.REWARD).orElseThrow(), 1e-6);
        settings.set(BazaarTax.SETTING, 0L);
        assertEquals(1_000, values.get(VisitorValue.RATE).orElseThrow(), "Cropshot Chip, tax free");
    }

    /** On Ironman the Garden Chips are the only way from Brass to coins: an NPC pays 1 coin for the reforge stones. */
    @Test
    void ironmanBrassIsWorthTheChips() {
        harness.prices().valuation(Valuation.NPC).npc("SKYMART_BROCHURE", 1).npc("LARGE_WALNUT", 1)
                .npc("SOWLEDGE_GARDEN_CHIP", 100_000).npc("CROPSHOT_GARDEN_CHIP", 250_000).npc("HAY", 24_000);
        show("Jacob", "Items Required:", " Enchanted Hay Bale x2", "Rewards:", " +120 Copper");
        assertEquals(500, values.get(VisitorValue.RATE).orElseThrow());
        assertEquals(12_000, values.get(VisitorValue.PROFIT).orElseThrow());
    }

    /** Jeff opens the chips at Garden IV (garden.md). Before that, Brass on Ironman buys nothing an NPC pays for. */
    @Test
    void chipsCountOnlyOnceTheyAreSold() {
        harness.prices().valuation(Valuation.NPC).npc("SKYMART_BROCHURE", 1).npc("LARGE_WALNUT", 1)
                .npc("SOWLEDGE_GARDEN_CHIP", 100_000).npc("CROPSHOT_GARDEN_CHIP", 250_000);
        assertEquals(500, VisitorQuote.best(harness.prices(), new VisitorQuote.Fees(0, 0, 4)).orElseThrow().rate());
        assertEquals(500, VisitorQuote.best(harness.prices(), FREE).orElseThrow().rate(), "level not read: as before");
        var early = VisitorQuote.best(harness.prices(), new VisitorQuote.Fees(0, 0, 3)).orElseThrow();
        assertEquals("SkyMart Brochure", early.item());
        assertEquals(.01, early.rate(), 1e-9);
    }

    /** SkyMart wants a Pest Repellent (15 Brass) and 25 Brass for one Pest Repellent MAX. */
    @Test
    void repellentMaxCostsTheRepellentToo() {
        harness.prices().valuation(Valuation.NPC).npc("SKYMART_BROCHURE", 1).npc("LARGE_WALNUT", 1)
                .npc("PEST_REPELLENT_MAX", 4_000);
        var best = VisitorQuote.best(harness.prices(), FREE).orElseThrow();
        assertEquals("Pest Repellent MAX", best.item());
        assertEquals(100, best.rate(), 1e-9);
    }

    /** A first visit counts for the milestones and Green Thumb for good, so a loss in coins is no reason to refuse. */
    @Test
    void noRedOnAVisitorNeverServedBefore() {
        for (String served : List.of("0", "3")) {
            harness.accept(new Facts.MenuOpened(1, GameText.of("Jacob"), 54));
            harness.accept(new Facts.MenuContents(1, List.of(
                    new SlotItem(13, "minecraft:player_head", null, 1, GameText.of("Jacob"),
                            List.of(GameText.of("Times Visited: 5"), GameText.of("Offers Accepted: " + served))),
                    new SlotItem(29, "minecraft:clay", null, 1, GameText.of("Accept Offer"),
                            List.of(GameText.of("Items Required:"), GameText.of("Enchanted Hay Bale x500"),
                                    GameText.of("Rewards:"), GameText.of("+2 Brass"))))));
            var tint = harness.services().slotOverlays().iconDecoration("Accept Offer", List.of(), state.menu());
            assertEquals(served.equals("0"), tint.isEmpty());
        }
    }

    @Test
    void whatYouPayPerBrass() {
        show("Jacob", "Items Required:", " Enchanted Hay Bale x30", "Rewards:", " +100 Copper");
        var offer = VisitorOffer.read(state.menu().orElseThrow(), "").orElseThrow();
        var panel = VisitorQuote.price(offer, harness.prices(), false, Optional.empty(), FREE).panel(offer, Optional.empty(), false, 0,
                java.util.OptionalLong.of(125)).toString();
        assertTrue(panel.contains("3.00 coins each"), panel);
        assertEquals("364k coins each", VisitorQuote.each(364_000));
        assertTrue(panel.contains("~2m"), panel);
    }
}
