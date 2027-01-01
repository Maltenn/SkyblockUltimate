package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuctionUndercutTest {
    @TempDir
    Path folder;
    private ReplayHarness harness;
    private Settings settings;
    private Instant now = Instant.EPOCH;

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = harness.kernel().services().get(Settings.class);
        harness.prices().lowestBin("GEM", 1000).averageBin("GEM", 1000, 1500);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private Size open(String type, String... ids) {
        Menu menu = new Menu(type, type, Optional.empty(), 54, List.of());
        harness.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
        List<SkyblockItem> items = java.util.Arrays.stream(ids).map(id ->
                ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), "Gem", List.of(), 64)
                        .orElseThrow()).toList();
        return harness.services().menuPanels().update(new MenuContents(Optional.of(menu), items),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    private void close() {
        harness.kernel().events().post(new MenuChanged(Optional.empty(), Optional.empty()));
    }

    private String sign() {
        return harness.services().signSuggestions().suggest(List.of("", "", "", ""))
                .map(answer -> answer.label() + "/" + answer.text()).orElse("");
    }

    @Test
    void stackValuesAndGracePeriod() {
        assertTrue(open("create_bin_auction", "GEM").width() > 0);
        var values = harness.session().values();
        assertEquals(63_900L, values.get(AuctionUndercut.PRICE).orElseThrow());
        assertEquals(64_000L, values.get(AuctionUndercut.LOWEST_BIN).orElseThrow());
        assertEquals(63_261L, values.get(AuctionUndercut.NET).orElseThrow());
        assertEquals("low_outlier", values.get(AuctionUndercut.FLAG).orElseThrow());
        now = now.plusSeconds(60);
        close();
        assertTrue(values.get(AuctionUndercut.PRICE).isEmpty());
        assertTrue(values.get(AuctionUndercut.LOWEST_BIN).isEmpty());
        assertTrue(values.get(AuctionUndercut.NET).isEmpty());
        assertTrue(values.get(AuctionUndercut.FLAG).isEmpty());
        now = now.plusSeconds(29);
        assertEquals("List for 63.9k/63900", sign());
        now = now.plusSeconds(1);
        assertEquals("", sign());
    }

    @Test
    void classicAndHiddenFees() {
        settings.set(AuctionUndercut.FEES, false);
        assertTrue(open("create_auction", "GEM").width() > 0);
        assertEquals("Start at 63.9k/63900", sign());
        assertEquals(60_705L, harness.session().values().get(AuctionUndercut.NET).orElseThrow());
        close();
        assertEquals(Size.ZERO, open("auction_house", "GEM"));
        assertEquals("", sign());
    }

    private String drawn() {
        var canvas = new TextCanvas(400, 60);
        harness.services().menuPanels().drawList().replay(canvas);
        return canvas.toString();
    }

    /** A big sale in Derpy's term: what is left, and what waiting for the next mayor brings. */
    @Test
    void quadTaxes() {
        harness.prices().lowestBin("BLADE", 800_000);
        open("create_bin_auction", "BLADE");
        var values = harness.session().values();
        assertEquals(49_567_000L, values.get(AuctionUndercut.NET).orElseThrow());
        assertFalse(drawn().contains("Quad Taxes"));
        close();
        harness.election(Optional.of(new Election.Snapshot("Derpy", "key", List.of(new Election.Perk("QUAD TAXES!!!", "")),
                Optional.empty(), Election.Term.at(now).year(), now, List.of(), false)));
        open("create_bin_auction", "BLADE");
        assertEquals(48_034_000L, values.get(AuctionUndercut.NET).orElseThrow());
        assertTrue(drawn().contains("Quad Taxes: +1.5M"), this::drawn);
    }

    @Test
    void independentSwitches() {
        settings.set(AuctionUndercut.PANEL, false);
        assertEquals(Size.ZERO, open("create_bin_auction", "GEM"));
        close();
        assertEquals("List for 63.9k/63900", sign());
        settings.set(AuctionUndercut.SIGN, false);
        assertEquals("", sign());
    }

    @Test
    void noItemAmbiguityOrBazaar() {
        assertEquals(Size.ZERO, open("create_bin_auction"));
        assertEquals(Size.ZERO, open("create_bin_auction", "GEM", "OTHER"));
        harness.prices().bazaar("OTHER", 20, 19);
        assertTrue(open("create_bin_auction", "OTHER").width() > 0);
        assertEquals("bazaar_item", harness.session().values().get(AuctionUndercut.FLAG).orElseThrow());
        assertTrue(harness.session().values().get(AuctionUndercut.PRICE).isEmpty());
        assertEquals("", sign());
    }

    @Test
    void warpDropsSuggestion() {
        open("create_bin_auction", "GEM");
        close();
        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        assertEquals("", sign());
    }

    private String typed(String text) {
        return harness.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.SIGN, text,
                List.of(text, "", "", ""), 0)).map(TextInputs.Hint::label).orElse("");
    }

    @Test
    void aTypedPriceShowsWhatIsKept() {
        assertEquals("", typed("5000000"));
        open("create_bin_auction", "GEM");
        close();
        assertEquals("You keep 4.9M · fee to list 50k", typed("5000000"));
        assertEquals("You keep more at 9,999,999", typed("10,050,000"));
        assertEquals("", typed("336"));
        assertEquals("", typed("5m"));
        assertEquals("", typed("99999999999"));
        settings.set(AuctionUndercut.FEES, false);
        assertEquals("", typed("5000000"));
        settings.set(AuctionUndercut.FEES, true);
        open("create_auction", "UNPRICED");
        close();
        assertEquals("", sign());
        assertEquals("You keep 4.7M · fee to list 250k", typed("5000000"));
        now = now.plusSeconds(30);
        assertEquals("", typed("5000000"));
    }

    @Test
    void recordedClockPatterns() {
        var catalog = new PatternCatalog();
        for (var pattern : List.of(ListingTime.DURATION, ListingTime.FEE)) {
            catalog.add(pattern, Confidence.VERIFIED, "live recording 2026-12-17");
            for (String example : pattern.examples()) assertTrue(catalog.match(pattern, example).matches());
        }
    }

    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
    private static final String SOCKETS = """
            {"COMBAT_0":"PERFECT","COMBAT_0_gem":"JASPER","JASPER_1":{"quality":"PERFECT"},
             "SAPPHIRE_0":"FLAWLESS","RUBY_0":"FINE"}""";

    private SkyblockItem boots(String sockets, int count) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"BOOTS\",\"gems\":" + sockets + "}"),
                "Boots", List.of(), count).orElseThrow();
    }

    private String listing(String title, SkyblockItem item) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        harness.accept(new Facts.MenuContents(1, List.of(new SlotItem(13, "minecraft:diamond_boots",
                item.id(), item.count(), GameText.of(item.name()), List.of()))));
        var panels = harness.services().menuPanels();
        var menu = harness.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of(item)), Themes.MODERN, layout);
        var canvas = new TextCanvas(150, 50);
        panels.drawList().replay(canvas);
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
        return canvas.toString();
    }

    private void gemPrices() {
        harness.prices().bazaar("PERFECT_JASPER_GEM", 3_000_000, 2_000_000)
                .bazaar("FLAWLESS_SAPPHIRE_GEM", 600_000, 400_000)
                .bazaar("FINE_RUBY_GEM", 12_000, 9_000);
    }

    @Test
    void sellLooseGemsWithoutChangingTheEstimateOrListing() {
        gemPrices();
        harness.prices().lowestBin("BOOTS", 10_000_000);
        var item = boots(SOCKETS, 1);
        var estimate = ItemEstimate.of(item, harness.prices(), null).orElseThrow();
        assertEquals(List.of(new ItemEstimate.Line("gems", "Gemstones",
                "2 Perfect Jasper, Fine Ruby, Flawless Sapphire", 5_946_000, 6_612_000)), estimate.lines());
        assertEquals(15_946_000, estimate.total());
        var values = harness.session().values();
        for (String title : List.of("Create BIN Auction", "Create Auction")) {
            String panel = listing(title, item);
            assertTrue(panel.contains(title.contains("BIN") ? "List for" : "Start at"), panel);
            assertTrue(panel.contains("2 Perfect Jasper, 1 Flawless Sapphire"), panel);
            assertTrue(panel.contains("Gemstone Grinder, Dwarven Mines (87.5 199 -115.5)"), panel);
            assertFalse(panel.contains("Fine Ruby"), panel);
            assertTrue(panel.contains("3.2M") && !panel.contains("3.2M+"), panel);
            assertEquals(3_245_000L, values.get(AuctionUndercut.GEMS).orElseThrow());
            // The gems count too: the cheapest boots have none.
            assertEquals(15_900_000L, values.get(AuctionUndercut.PRICE).orElseThrow());
            harness.accept(new Facts.MenuClosed(1));
            assertTrue(values.get(AuctionUndercut.GEMS).isEmpty());
        }
    }

    @Test
    void missingPriceLeavesAKnownMinimumEvenWithoutABin() {
        harness.prices().bazaar("PERFECT_JASPER_GEM", 3_000_000, 2_000_000);
        settings.set(BazaarTax.SETTING, 250L);
        String panel = listing("Create BIN Auction", boots(SOCKETS, 1));
        assertTrue(panel.contains("No BIN to undercut") && panel.contains("2.9M+"), panel);
        assertTrue(panel.contains("2 Perfect Jasper") && !panel.contains("Sapphire"), panel);
        assertEquals(2_900_000L, harness.session().values().get(AuctionUndercut.GEMS).orElseThrow());
        harness.accept(new Facts.MenuClosed(1));
        String plain = listing("Create BIN Auction", boots("{}", 1));
        assertTrue(plain.contains("No BIN to undercut") && !plain.contains("Grinder"), plain);
        assertTrue(harness.session().values().get(AuctionUndercut.GEMS).isEmpty());
    }

    @Test
    void floorAppliesToTheCombinedGainAndIgnoresUnknownQualities() {
        settings.set(BazaarTax.SETTING, 0L);
        harness.prices().bazaar("FINE_RUBY_GEM", 80_000, 60_000).bazaar("NEW_OPAL_GEM", 500_000, 400_000);
        String small = listing("Create Auction", boots("{\"RUBY_0\":\"FINE\",\"OPAL_0\":\"NEW\"}", 1));
        assertFalse(small.contains("Grinder"), small);
        assertEquals(50_000L, harness.session().values().get(AuctionUndercut.GEMS).orElseThrow());
        harness.accept(new Facts.MenuClosed(1));
        String pair = listing("Create Auction", boots("{\"RUBY_0\":\"FINE\",\"RUBY_1\":\"FINE\"}", 1));
        assertTrue(pair.contains("100k") && pair.contains("2 Fine Ruby"), pair);
    }

    @Test
    void stacksAndNpcValuationSkipGemSales() {
        gemPrices();
        assertFalse(listing("Create BIN Auction", boots(SOCKETS, 64)).contains("Grinder"));
        harness.accept(new Facts.MenuClosed(1));
        harness.prices().valuation(Valuation.NPC).lowestBin("BOOTS", 10_000_000);
        String panel = listing("Create BIN Auction", boots(SOCKETS, 1));
        assertTrue(panel.contains("List for") && !panel.contains("Grinder"), panel);
        assertTrue(harness.session().values().get(AuctionUndercut.GEMS).isEmpty());
    }

    private final SkyblockItem gem = ItemReader.read(ItemReader.parseJson("{\"id\":\"GEM\"}"), "Gem",
            List.of(), 64).orElseThrow();

    private String duration(String time, String fee) {
        harness.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(13, "minecraft:diamond", "GEM", 64, GameText.of("Gem"), List.of()),
                new SlotItem(31, "minecraft:gold_ingot", null, 1, GameText.of("Item price: 74,000 coins"),
                        List.of(GameText.of("Extra fee: +740 coins (1%)"))),
                new SlotItem(33, "minecraft:clock", null, 1, GameText.of("Duration: " + time),
                        List.of(GameText.of("How long the item will be up for sale."), GameText.of(""),
                                GameText.of(fee), GameText.of(""), GameText.of("Click to edit!"))))));
        var menu = harness.kernel().services().get(SkyblockState.class).menu();
        var panels = harness.services().menuPanels();
        panels.update(new MenuContents(menu, List.of(gem)), Themes.MODERN, layout);
        var canvas = new TextCanvas(100, 50);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void clockLoreAloneRefreshesThePanelAndTheSign() {
        harness.accept(new Facts.MenuOpened(1, GameText.of("Create BIN Auction"), 54));
        var values = harness.session().values();
        String six = duration("6 Hours", "Extra fee: +45 coins");
        assertTrue(six.contains("6 hours") && six.contains("45") && six.contains("684")
                && six.contains("63,216") && !six.contains("not included"), six);
        assertEquals(63_216L, values.get(AuctionUndercut.NET).orElseThrow());
        duration("6 Hours", "Extra fee: +45 coins"); // identical packet, cached panel
        assertEquals(63_216L, values.get(AuctionUndercut.NET).orElseThrow());
        String changed = duration("6 Hours", "Extra fee: +46 coins");
        assertTrue(changed.contains("63,215"), changed);
        String longer = duration("14 Days", "Extra fee: +55,200 coins");
        assertTrue(longer.contains("2 days ~1,200, 14 days 55,200"), longer);
        assertEquals(8_061L, values.get(AuctionUndercut.NET).orElseThrow());
        harness.accept(new Facts.MenuClosed(1));
        assertEquals("You keep 439,800 · fee to list 60,200", typed("500000"));
        harness.accept(new Facts.MenuOpened(1, GameText.of("Create BIN Auction"), 54));
        assertEquals("", typed("500000"));
        for (String fee : List.of("", "Extra fee: +740 coins (1%)", "Extra fee: +4,5 coins", "Extra fee: +0 coins")) {
            String unknown = duration("6 Hours", fee);
            assertTrue(unknown.contains("Duration fee not included"), unknown);
            assertEquals(63_261L, values.get(AuctionUndercut.NET).orElseThrow());
        }
        harness.accept(new Facts.MenuClosed(1));
        assertEquals("You keep 495k · fee to list 5k", typed("500000"));
    }

    @Test
    void classicUsesTheMenuEvenWhenThereIsNoTableEntry() {
        harness.prices().lowestBin("GEM", 100_000);
        harness.accept(new Facts.MenuOpened(1, GameText.of("Create Auction"), 54));
        assertFalse(duration("14 Days", "Extra fee: +55200 coins").contains("2 days ~"));
        assertTrue(duration("1 Hour", "Extra fee: +1 coin").contains("1 hour"));
        String custom = duration("3 Days 1 Hour", "Extra fee: +4000 coins");
        assertTrue(custom.contains("3d 1h") && custom.contains("4,000"), custom);
        harness.accept(new Facts.MenuClosed(1));
        assertEquals("You keep 471,000 · fee to list 29,000", typed("500000"));
        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        assertEquals("", typed("500000"));
    }

    @Test
    void feeCommand() {
        assertTrue(harness.services().modCommands().run("fee 12.5m").toString().contains("12,125,000"));
    }

    /** The Create BIN Auction menu with one stack of 64 and a price icon. */
    private Optional<String> list(String id, String price) {
        var icon = new io.github.maltenn.skyblockultimate.api.skyblock.MenuItem(31, "minecraft:gold_ingot", Optional.empty(), 1,
                "Item price: " + price + " coins", List.of(), false, 'f');
        Menu menu = new Menu("create_bin_auction", "Create BIN Auction", Optional.empty(), 54, List.of(icon));
        harness.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), "Gem", List.of(), 64).orElseThrow();
        harness.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of(item)),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var button = ItemReader.read(java.util.Map.of("id", io.github.maltenn.skyblockultimate.api.item.ItemGuard.MENU_ICON_ID),
                "Create BIN Auction", List.of("Click to submit!"), 1).orElseThrow();
        return harness.services().itemGuard().check(button, io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action.MENU);
    }

    /** The menu as recorded live on 2026-12-17, with a made-up price: the button itself says it too. */
    @Test
    void theCreateBinPageSaysItsPrice() {
        var lore = List.of("This item will be added to the auction", "house for other players to", "purchase.", "",
                "Item: Some Boots", "Auction duration: 6 Hours", "Item price: 12,500 coins", "", "Creation fee: 170 coins", "",
                "Click to submit!");
        assertEquals(12_500, ListingGuard.asked(lore, Optional.empty()).orElseThrow());
        assertTrue(ListingGuard.button("Create BIN Auction"));
        assertTrue(ListingGuard.asked(List.of("No item selected!"), Optional.empty()).isEmpty());
        assertFalse(ListingGuard.button("Switch to Auction"));
    }

    @Test
    void aBinFarFromTheMarketAsksOnce() {
        // 64 at 100k each: lowest 6.4M, usual 9.6M.
        harness.prices().lowestBin("GEM", 100_000).averageBin("GEM", 150_000, 150_000);
        assertTrue(list("GEM", "6,300,000").isEmpty(), "an undercut is normal");
        assertTrue(list("GEM", "3,300,000").isEmpty(), "half the market can be a quick sale");
        assertEquals(Optional.of("lowest BIN is 6.4M, you ask 630k"), list("GEM", "630,000"));
        assertTrue(list("GEM", "630,000").isEmpty(), "the second click lists it");
        assertEquals(Optional.of("lowest BIN is 6.4M, you ask 96M and pay 1.9M to list"), list("GEM", "96,000,000"));
        assertTrue(list("GEM", "96,000,000").isEmpty());
        // The usual price is the lower one while the lowest BIN is a lone high listing.
        harness.prices().lowestBin("GEM", 400_000);
        assertEquals(Optional.of("it usually sells for 9.6M, you ask 630k"), list("GEM", "630,000"));
        assertTrue(list("GEM", "630,000").isEmpty());
        harness.prices().npc("GEM", 20_000);
        assertEquals(Optional.of("an NPC pays 1.3M, you ask 630k"), list("GEM", "630,000"));
        assertTrue(list("GEM", "630,000").isEmpty());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void noTrustworthyPriceNoQuestion() {
        assertTrue(list("NEW", "1").isEmpty(), "no lowest BIN");
        assertTrue(list("GEM", "500").isEmpty(), "64k at stake is too little to ask");
        harness.prices().lowestBin("GEM", 100_000).averageBin("GEM", 100_000, 100_000).binUpdated(now.minusSeconds(7 * 3600));
        assertTrue(list("GEM", "630,000").isEmpty(), "prices seven hours old");
        harness.prices().binUpdated(now.minusSeconds(600));
        assertTrue(list("GEM", "630,000").isPresent());
        assertTrue(list("GEM", "630,000").isEmpty());
        assertTrue(list("GEM", "a lot of").isEmpty(), "a price line we cannot read");
        settings.set(AuctionUndercut.ASK_PERCENT, 0L);
        assertTrue(list("GEM", "630,000").isEmpty());
    }

    private SkyblockItem orb(String more) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"REAPER_ORB\"" + more + "}"), "Reaper Orb", List.of(), 1).orElseThrow();
    }

    /** The prices of 2026-12-30: Marc was told 54M for an orb whose cheapest rival was at 68M. */
    @Test
    void aRecombobulatedItemIsListedAgainstOthersLikeIt() {
        harness.prices().lowestBin("REAPER_ORB", 50_800_000).cleanBin("REAPER_ORB", 50_800_000, 30)
                .lowestBin("REAPER_ORB+RECOMB", 65_656_565).bazaar("RECOMBOBULATOR_3000", 10_250_000, 9_800_000);
        var values = harness.session().values();
        String plain = listing("Create BIN Auction", orb(""));
        assertEquals(50_700_000L, values.get(AuctionUndercut.PRICE).orElseThrow());
        assertFalse(plain.contains("recombobulated"), plain);
        harness.accept(new Facts.MenuClosed(1));
        String panel = listing("Create BIN Auction", orb(",\"rarity_upgrades\":1"));
        assertEquals(65_600_000L, values.get(AuctionUndercut.PRICE).orElseThrow());
        assertEquals(65_656_565L, values.get(AuctionUndercut.LOWEST_BIN).orElseThrow());
        assertTrue(panel.contains("Cheapest one recombobulated"), panel);
    }

    @Test
    void withoutARivalTheUpgradeStillCounts() {
        harness.prices().lowestBin("REAPER_ORB", 50_800_000).cleanBin("REAPER_ORB", 50_800_000, 30)
                .bazaar("RECOMBOBULATOR_3000", 10_250_000, 9_800_000);
        String panel = listing("Create BIN Auction", orb(",\"rarity_upgrades\":1"));
        assertEquals(58_900_000L, harness.session().values().get(AuctionUndercut.PRICE).orElseThrow());
        assertTrue(panel.contains("Priced by what its upgrades are worth"), panel);
        harness.accept(new Facts.MenuClosed(1));
        // One seller's hope is no market: nobody pays far more than an orb and a Recombobulator cost.
        harness.prices().lowestBin("REAPER_ORB+RECOMB", 500_000_000);
        harness.services().menuPanels().refresh();
        panel = listing("Create BIN Auction", orb(",\"rarity_upgrades\":1"));
        assertEquals(67_100_000L, harness.session().values().get(AuctionUndercut.PRICE).orElseThrow(), 100_000);
        assertTrue(panel.contains("building one is cheaper"), panel);
    }

    /** The orb again, with a book nobody has a price for: it may be worth a lot, or nothing. */
    @Test
    void aDearRivalAndAPartWithoutAPriceIsNoAdvice() {
        harness.prices().lowestBin("REAPER_ORB", 50_800_000).cleanBin("REAPER_ORB", 50_800_000, 30)
                .lowestBin("REAPER_ORB+RECOMB", 500_000_000).bazaar("RECOMBOBULATOR_3000", 10_250_000, 9_800_000);
        var item = orb(",\"rarity_upgrades\":1,\"enchantments\":{\"ultimate_unheard_of\":5}");
        String panel = listing("Create BIN Auction", item);
        assertTrue(panel.contains("Some upgrades have no price"), panel);
        assertTrue(panel.contains("set your own price"), panel);
        assertFalse(panel.contains("Tab in the price sign"), panel);
        assertEquals("", sign());
        harness.accept(new Facts.MenuClosed(1));
        harness.prices().lowestBin("REAPER_ORB+RECOMB", 80_000_000);
        harness.services().menuPanels().refresh();
        panel = listing("Create BIN Auction", item);
        assertFalse(panel.contains("set your own price"), "the book may be worth that: " + panel);
        assertFalse(sign().isEmpty());
    }

    @Test
    void oldPricesSaySo() {
        now = now.plusSeconds(100 * 3600);
        harness.prices().binUpdated(now.minusSeconds(6 * 3600));
        assertTrue(listing("Create BIN Auction", gem).contains("Auction prices 6h old"));
    }

    @Test
    void theKeyOfTheClosestRivals() {
        var prices = harness.prices().lowestBin("REAPER_ORB", 10).lowestBin("REAPER_ORB+RECOMB", 20)
                .lowestBin("REAPER_ORB+5STAR", 30);
        assertEquals("REAPER_ORB", prices.upgradedKey(orb(",\"upgrade_level\":4")));
        assertEquals("REAPER_ORB+RECOMB", prices.upgradedKey(orb(",\"rarity_upgrades\":1")));
        assertEquals("REAPER_ORB+5STAR", prices.upgradedKey(orb(",\"rarity_upgrades\":1,\"upgrade_level\":7")));
        prices.lowestBin("REAPER_ORB+5STAR+RECOMB", 30);
        assertEquals("REAPER_ORB+5STAR+RECOMB", prices.upgradedKey(orb(",\"rarity_upgrades\":1,\"upgrade_level\":7")));
        assertEquals("5+ stars, recombobulated", ListingPrice.words("REAPER_ORB+5STAR+RECOMB").orElseThrow());
        assertTrue(ListingPrice.words("BLUE_WHALE;4+100").isEmpty());
        // Your own orb at 65M is no overpriced one because a plain orb is cheaper.
        prices.lowestBin("REAPER_ORB", 50_800_000).lowestBin("REAPER_ORB+RECOMB", 65_656_565);
        var own = orb(",\"rarity_upgrades\":1");
        assertEquals(65_656_565, FairPrice.Market.read(own, prices, java.util.OptionalDouble.of(59_000_000)).lowest());
        assertEquals(50_800_000, FairPrice.Market.read(own, prices, java.util.OptionalDouble.of(50_800_000)).lowest());
    }

    private Size openPet(double exp) {
        Menu menu = new Menu("create_bin_auction", "create_bin_auction", Optional.empty(), 54, List.of());
        harness.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
        String info = "{\\\"type\\\":\\\"BLUE_WHALE\\\",\\\"tier\\\":\\\"LEGENDARY\\\",\\\"exp\\\":" + exp + "}";
        var pet = ItemReader.read(ItemReader.parseJson("{\"id\":\"PET\",\"petInfo\":\"" + info + "\"}"),
                "Blue Whale", List.of(), 1).orElseThrow();
        return harness.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of(pet)),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    @Test
    void aTrainedPetIsNotListedAtThePriceOfLevelOne() {
        harness.prices().lowestBin("BLUE_WHALE;4", 8_000_000);
        openPet(0);
        close();
        assertEquals("List for 8M/7990000", sign());
        // Level 100 sells for tens of millions. Nothing is filled in without a price for that level.
        openPet(26_000_000);
        assertTrue(drawn().contains("yours is level 100"), this::drawn);
        close();
        assertEquals("", sign());
        harness.prices().lowestBin("BLUE_WHALE;4+100", 45_000_000);
        harness.services().menuPanels().refresh();
        openPet(26_000_000);
        close();
        assertEquals("List for 44.9M/44900000", sign());
    }
}
