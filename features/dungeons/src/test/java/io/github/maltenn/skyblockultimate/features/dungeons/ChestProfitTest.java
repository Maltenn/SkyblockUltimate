package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfit.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChestProfitTest {
    private ReplayHarness game;
    private SkyblockState state;
    private Settings settings;
    private Values values;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> opened = new ArrayList<>();
    private final List<Map<String, Object>> valuable = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        state = game.kernel().services().get(SkyblockState.class);
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        // What a sale costs has its own tests: the others count whole prices.
        settings.set(BazaarTax.SETTING, 0L);
        game.services().triggers().listen(Id.of("dungeon.chest_profit_ready"), opened::add);
        game.services().triggers().listen(Id.of("dungeon.chest_valuable"), valuable::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
        game.prices().name("A", "Apple").bazaar("DUNGEON_CHEST_KEY", 40, 30)
                .bazaar("KISMET_FEATHER", 50, 20).bazaar("ESSENCE_WITHER", 10, 5);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    private SlotItem item(int slot, String name, String... lines) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                java.util.Arrays.stream(lines).map(GameText::of).toList());
    }

    private Menu page(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        return state.menu().orElseThrow();
    }

    private Menu run(String status) {
        return page("Master Catacombs - Floor V",
                item(11, "Gold", "Contents", "Apple", "Wither Essence x8", "", "Cost", "FREE", "", status),
                item(12, "Wood", "Contents", "Apple", "", "Cost", "10 Coins"));
    }

    private Optional<SlotDecoration> decoration(Menu menu, int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private String panel() {
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(state.menu(), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        StringBuilder text = new StringBuilder();
        Painter reader = (Painter) Proxy.newProxyInstance(Painter.class.getClassLoader(), new Class<?>[]{Painter.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("text")) text.append(args[0]);
                    return null;
                });
        panels.drawList().replay(reader);
        return text.toString();
    }


    private float hover(Menu menu) {
        return game.services().menuPanels().hover(menu, menu.item(11).orElseThrow(), false,
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer())).height();
    }

    @Test
    void returningToAFinishedRunClearsProfitAtTheSameSlot() {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon_hub", null));
        var rewards = run("");
        assertTrue(decoration(rewards, 11).orElseThrow().text().isPresent());
        var list = page("Croesus", item(11, "The Catacombs", "Floor V", "No more chests to open!"));
        var finished = decoration(list, 11).orElseThrow();
        assertEquals("F5", finished.text().orElseThrow());
        assertEquals(0x90000000, finished.highlight().orElseThrow());
        assertTrue(values.get(BEST_PROFIT).isEmpty());
    }

    @Test
    void latePricesAndSettings() {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon_hub", null));
        settings.set(ALERT_VALUE, 99L);
        Menu menu = run("");
        assertTrue(panel().contains("M5"));
        assertTrue(values.get(INCOMPLETE).orElseThrow());
        assertTrue(decoration(menu, 11).orElseThrow().highlight().isEmpty());
        game.prices().lowestBin("A", 200).averageBin("A", 150, 100);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(139L, values.get(BEST_PROFIT).orElseThrow());
        assertEquals("Wood", values.get(SECOND).orElseThrow());
        assertTrue(panel().contains("Best"));
        assertTrue(decoration(menu, 11).orElseThrow().highlight().isPresent());
        assertTrue(decoration(menu, 12).orElseThrow().highlight().isPresent());
        assertEquals(0, hover(menu), "the panel lists the best chest already");
        settings.set(BREAKDOWN, false);
        assertTrue(hover(menu) > 0);
        settings.set(BREAKDOWN, true);
        settings.set(HOVER, false);
        assertEquals(0, hover(menu));
        settings.set(SLOT_MARKS, false);
        assertTrue(decoration(menu, 11).orElseThrow().highlight().isEmpty());
        settings.set(KEY_MARGIN, 61L);
        assertTrue(values.get(SECOND).isEmpty());
        settings.set(KEY_MARGIN, 0L);
        settings.set(KEY_ADVICE, false);
        assertTrue(values.get(SECOND).isEmpty());
        settings.set(PRICE, "buy");
        assertEquals(179L, values.get(BEST_PROFIT).orElseThrow());
        settings.set(ESSENCE, false);
        assertEquals(99L, values.get(BEST_PROFIT).orElseThrow());
        settings.set(STEADY_PRICES, false);
        assertEquals(198L, values.get(BEST_PROFIT).orElseThrow());
        settings.set(BREAKDOWN, false);
        assertFalse(panel().contains("Apple"));
        settings.set(PANEL, false);
        assertTrue(panel().isEmpty());
        assertEquals(1, opened.size());
        assertEquals(2, valuable.size());
        settings.set(Setting.toggle("dungeons.chest_profit.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(BEST).isEmpty());
        assertTrue(values.get(INCOMPLETE).isEmpty());
        assertTrue(decoration(menu, 11).isEmpty());
    }

    @Test
    void openAndReturn() {
        game.prices().bazaar("A", 100, 100);
        run("");
        settings.set(REROLL_BELOW, 100L);
        page("Gold Chest", item(1, "Wither Essence x8"), item(2, "Open Reward Chest", "FREE"),
                item(3, "Reroll Chest"));
        assertTrue(panel().contains("Better reroll for"));
        assertEquals(40L, values.get(OPEN_PROFIT).orElseThrow());
        assertEquals("Wood", values.get(BEST).orElseThrow());
        game.accept(new Facts.MenuContents(1, List.of(item(1, "Wither Essence x8"),
                item(2, "Open Reward Chest", "FREE"), item(3, "Reroll Chest", "You already rerolled a chest!"))));
        assertTrue(panel().contains("Kismet"));
        assertTrue(values.get(REROLLED).orElseThrow());
        assertEquals(-10L, values.get(OPEN_PROFIT).orElseThrow(), "a feather is bought for 50, not sold for 20");
        settings.set(KISMET_COST, false);
        assertFalse(panel().contains("Kismet"));
        assertEquals(40L, values.get(OPEN_PROFIT).orElseThrow());
        run("Already opened!");
        assertTrue(panel().contains("Opened"));
        assertEquals(50L, values.get(BEST_PROFIT).orElseThrow(), "100 for the apple, 10 coins, 40 to buy the key");
        assertEquals("Wood", values.get(SECOND).orElseThrow());
        assertTrue(panel().contains("Key"));
        assertEquals(1, opened.size());
        assertTrue(values.get(OPEN_PROFIT).isEmpty());
        page("Catacombs - Floor VII", item(12, "Wood", "Contents", "Apple", "", "FREE"));
        assertEquals(100L, values.get(BEST_PROFIT).orElseThrow());
        assertEquals(2, opened.size());
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(BEST).isEmpty());
    }

    /** One chest with an item from the Auction House, one with something from the Bazaar. */
    @Test
    void aChestThatOnlyPaysBeforeTheFeesIsALoss() {
        settings.set(BazaarTax.SETTING, 125L);
        game.prices().lowestBin("A", 2_010_000).name("B", "Berry").bazaar("B", 1_100_000, 1_000_000);
        page("Catacombs - Floor VII", item(11, "Bedrock", "Contents", "Apple", "", "Cost", "2,000,000 Coins"),
                item(12, "Diamond", "Contents", "Berry", "", "Cost", "990,000 Coins"));
        // 1% to list, 1% to collect; the Bazaar keeps 1.25%.
        assertTrue(values.get(BEST).isEmpty());
        game.prices().lowestBin("A", 2_100_000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals("Bedrock", values.get(BEST).orElseThrow());
        assertEquals(58_000L, values.get(BEST_PROFIT).orElseThrow());
        // A bought key costs its whole price.
        assertTrue(values.get(SECOND).isEmpty());
        game.accept(new Facts.MenuClosed(1));
    }

    /** Best chest and profit are after fees, the tracker that Earnings reads takes the price. */
    @Test
    void theTrackerCountsLootAtItsPrice() {
        settings.set(BazaarTax.SETTING, 125L);
        game.prices().name("B", "Berry").bazaar("B", 1_100_000, 1_000_000);
        page("Catacombs - Floor VII", item(12, "Diamond", "Contents", "Berry", "", "Cost", "900,000 Coins"));
        assertEquals(87_500L, values.get(BEST_PROFIT).orElseThrow());
        page("Catacombs - Floor VII", item(12, "Diamond", "Contents", "Berry", "", "Cost", "900,000 Coins", "", "Already opened!"));
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(ChestClaims.TRACKER);
        assertEquals(100_000, tracker.total("profit"));
        assertEquals(1, tracker.total("opened"));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void ignoresUnrelatedAndWaitsForLore() {
        page("Kuudra", item(1, "Wood", "Contents", "Apple", "", "FREE"));
        assertTrue(values.get(INCOMPLETE).isEmpty());
        page("Catacombs - Floor VII", item(11, "Gold", "Contents", "Apple", "", "FREE"), item(12, "Wood"));
        assertTrue(opened.isEmpty());
        game.accept(new Facts.MenuContents(1, List.of(item(11, "Gold", "Contents", "Apple", "", "FREE"),
                item(12, "Wood", "Contents", "Wither Essence", "", "FREE"))));
        assertEquals(1, opened.size());
        assertEquals("F7", opened.getFirst().get("floor"));
        assertTrue(valuable.isEmpty());
    }

    @Test
    void profileAndServerReset() {
        game.prices().bazaar("A", 100, 100);
        run("");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b11"), false));
        assertTrue(values.get(BEST).isEmpty());
        run("");
        assertTrue(values.get(BEST).isPresent());
        values.publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.SERVER).set("mini2");
        assertTrue(values.get(BEST).isEmpty());
    }

    @Test
    void marksTheRerollOfAGoodChest() {
        game.prices().bazaar("A", 6_000_000, 6_000_000).bazaar("ESSENCE_WITHER", 6000, 5000);
        run("");
        page("Gold Chest", item(1, "Wither Essence x8"), item(31, "Open Reward Chest", "FREE"), item(32, "Reroll Chest"));
        assertFalse(panel().contains("Keep this"));
        assertTrue(decoration(state.menu().orElseThrow(), 32).isEmpty(), "a poor chest may be rerolled");
        run("");
        page("Wood Chest", item(1, "Wither Essence x800"), item(31, "Open Reward Chest", "FREE"), item(32, "Reroll Chest"));
        assertTrue(panel().contains("Wood"));
        assertEquals(4_000_000L, values.get(OPEN_PROFIT).orElseThrow());
        assertTrue(decoration(state.menu().orElseThrow(), 32).isEmpty());
        settings.set(KEEP_FROM, 4_000_000L);
        assertTrue(decoration(state.menu().orElseThrow(), 32).orElseThrow().highlight().isPresent());
        assertTrue(panel().contains("Keep this"));
        settings.set(KEEP_FROM, 0L);
        assertTrue(decoration(state.menu().orElseThrow(), 32).isEmpty());
        assertFalse(panel().contains("Keep this"));
    }

    @Test
    void starsWhatThePlayerWaitsFor() {
        settings.set(FAVORITES, "Pear, Wither Essence");
        Menu menu = run("");
        assertEquals("★", decoration(menu, 11).orElseThrow().corner().orElseThrow());
        assertTrue(decoration(menu, 12).orElseThrow().corner().isEmpty());
        assertTrue(panel().contains("★"));
        page("Gold Chest", item(1, "Wither Essence x8"), item(31, "Open Reward Chest", "FREE"), item(32, "Reroll Chest"));
        Menu open = state.menu().orElseThrow();
        assertTrue(panel().contains("Keep this"), "whatever it is worth");
        assertEquals("★", decoration(open, 1).orElseThrow().corner().orElseThrow());
        assertTrue(decoration(open, 32).orElseThrow().highlight().isPresent());
    }

    @Test
    void npcProfilesCountNpcPrices() {
        game.prices().bazaar("A", 100, 100).valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        run("");
        assertTrue(values.get(INCOMPLETE).orElseThrow(), "no NPC price is unknown, not the market's");
        game.prices().npc("A", 25);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(panel().contains("NPC"));
        assertEquals("Wood", values.get(BEST).orElseThrow());
        assertEquals(15L, values.get(BEST_PROFIT).orElseThrow());
        settings.set(PRICE, "sell");
        assertFalse(panel().contains("NPC"));
        assertEquals(140L, values.get(BEST_PROFIT).orElseThrow());
    }

    private double claimed(String counter) {
        return game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(ChestClaims.TRACKER).total(counter);
    }

    private void gold() {
        page("Gold Chest", item(1, "Wither Essence x8"), item(2, "Open Reward Chest", "FREE"), item(3, "Reroll Chest"));
        panel();
    }

    @Test
    void aBookInChatNamesItsEnchantment() {
        game.prices().bazaar("ENCHANTMENT_GIANT_KILLER_7", 1000, 900);
        run("");
        page("Gold Chest", new SlotItem(1, "minecraft:enchanted_book",
                "{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"giant_killer\":7}}", 1, GameText.of("Enchanted Book"),
                List.of(GameText.of("Giant Killer VII"))), item(2, "Open Reward Chest", "FREE"), item(3, "Reroll Chest"));
        var book = io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.parseJson(
                        "{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"giant_killer\":7}}"), "Enchanted Book", List.of(), 1).orElseThrow();
        game.services().menuPanels().update(new MenuContents(state.menu(), List.of(book)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        game.accept(new Facts.Chat(GameText.of("    Enchanted Book (Giant Killer VII)"), false));
        assertEquals(1, claimed("opened"));
    }

    @Test
    void anOpenedChestCountsOnce() {
        game.prices().bazaar("A", 100, 100);
        run("");
        gold();
        assertEquals(0, claimed("opened"), "looking is not opening");
        game.accept(new Facts.Chat(GameText.of("    Oak Log"), false));
        assertEquals(0, claimed("opened"));
        game.accept(new Facts.Chat(GameText.of("    Wither Essence x8"), false));
        assertEquals(1, claimed("opened"));
        assertEquals(40, claimed("profit"));
        run("Already opened!");
        assertEquals(1, claimed("opened"), "the list says the same once more");
    }

    @Test
    void oneFeatherIsPaidOncePerRun() {
        game.prices().bazaar("A", 100, 100).bazaar("KISMET_FEATHER", 20, 20);
        run("");
        // The game says so on every chest of the run.
        for (String tier : List.of("Gold", "Wood")) {
            page(tier + " Chest", item(1, "Wither Essence x8"), item(2, "Open Reward Chest", "FREE"),
                    item(3, "Reroll Chest", "You already rerolled a chest!"));
            panel();
            game.accept(new Facts.Chat(GameText.of("    Wither Essence x8"), false));
        }
        assertEquals(2, claimed("opened"));
        assertEquals(60, claimed("profit"), "40 for each chest, 20 for the one feather");
    }

    @Test
    void aChestOpenedBeforeWeLookedIsNotCounted() {
        game.prices().bazaar("A", 100, 100);
        run("Already opened!");
        assertEquals(0, claimed("opened"));
        page("Croesus", item(11, "The Catacombs", "Floor V"));
        run("");
        run("Already opened!");
        assertEquals(1, claimed("opened"));
        assertEquals(140, claimed("profit"));
    }

    @Test
    void countsYourFeathers() {
        Runnable open = () -> page("Gold Chest", item(1, "Wither Essence x8"), item(31, "Open Reward Chest", "FREE"),
                item(32, "Reroll Chest"));
        run("");
        settings.set(REROLL_BELOW, 100L);
        open.run();
        assertFalse(panel().contains("Kismet"), "the inventory was not read yet");
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        assertTrue(panel().contains("Kismet Feathers0"), panel());
        assertEquals("0", decoration(state.menu().orElseThrow(), 32).orElseThrow().text().orElseThrow());
        var sacks = values.publish(SackStock.STOCK);
        sacks.set(new SackStock(List.of(new SackStock.Entry("Kismet Feather", Optional.of("KISMET_FEATHER"), 3, true, 0))));
        assertTrue(panel().contains("Kismet Feathers3"), panel());
        settings.set(FEATHERS, false);
        assertTrue(decoration(state.menu().orElseThrow(), 32).isEmpty());
        assertFalse(panel().contains("Feathers"));
    }
}
