package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChestLootTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16", OTHER = "691d6a3b-23ea-4541-80b5-771facc73b17";
    private Instant now = Instant.ofEpochSecond(1_000_000);
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1A", MiningTab.CRYSTAL_HOLLOWS, "Apple", PROFILE);
        values = game.kernel().services().get(Values.class);
        game.prices().bazaar("ROUGH_AMBER_GEM", 12, 10).bazaar("FINE_RUBY_GEM", 40_000, 30_000)
                .bazaar("ESSENCE_GOLD", 2_000, 1_000).name("GOBLIN_EGG", "Goblin Egg").bazaar("GOBLIN_EGG", 3_000, 2_000)
                .name("FTX", "FTX 3070").bazaar("FTX", 200_000, 150_000);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void chestSaying(String header, String... items) {
        chat(header);
        chat("  REWARDS");
        for (String item : items) chat("    " + item);
        chat("▬".repeat(64));
    }

    private void chest(String... items) {
        chestSaying("  CHEST LOCKPICKED ", items);
    }

    private long value(ValueKey<Long> key) {
        return values.get(key).orElseThrow();
    }

    private String card(boolean expanded) {
        return ChestLoot.content(new ValueReader() {
            @SuppressWarnings("unchecked")
            @Override public <T> Optional<T> get(ValueKey<T> key) {
                return key.equals(HudWidget.EXPANDED) ? (Optional<T>) Optional.of(expanded) : values.get(key);
            }
        }).toString();
    }

    private static SkyblockItem item(String id, String name, int count) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), count, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void countsPricesAndRates() {
        assertEquals(Element.EMPTY, ChestLoot.content(values), "nothing before the first chest");
        chest("Gemstone Powder x537", "⸕ Rough Amber Gemstone x24", "Goblin Egg");
        chest("❤ Fine Ruby Gemstone", "Gold Essence x3", "Mithril Powder x153");
        assertEquals(2, value(ChestLoot.CHESTS));
        assertEquals(240 + 2_000 + 30_000 + 3_000, value(ChestLoot.COINS));
        assertEquals(17_620, value(ChestLoot.PER_CHEST));
        assertEquals(0, value(ChestLoot.PER_HOUR), "no rate before it is measured");
        assertFalse(card(false).contains("/h"));
        assertFalse(card(false).contains("Powder"));
        for (int i = 0; i < 4; i++) {
            now = now.plusSeconds(60);
            chest("Goblin Egg");
        }
        assertTrue(value(ChestLoot.PER_HOUR) > 0);
        assertTrue(value(ChestLoot.CHESTS_PER_HOUR) > 0);
        assertEquals(43_240, value(ChestLoot.COINS));
        String card = card(false);
        assertTrue(card.contains("Ruby ×1") && card.contains("Goblin Eggs ×5") && card.contains("Gold Essence ×3"), card);
        assertFalse(card.contains("Amber"), "the three best only");
        assertTrue(card(true).contains("Amber ×24"));
        assertFalse(card.contains("Robot parts"));
    }

    @Test
    void worthFollowsPricesAndTheProfile() {
        chest("Goblin Egg", "Treasurite");
        assertEquals(2_000, value(ChestLoot.COINS));
        assertTrue(card(false).contains("2k or more"), card(false));
        game.prices().bazaar("GOBLIN_EGG", 9_000, 8_000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(8_000, value(ChestLoot.COINS));
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(0, value(ChestLoot.COINS));
        assertTrue(card(false).contains("price unknown"), "no NPC price means unknown, not nothing");
    }

    @Test
    void powderAloneIsAChestButNotWorthZero() {
        chest("Gemstone Powder x537");
        assertEquals(1, value(ChestLoot.CHESTS));
        assertFalse(card(false).contains("Loot,") || card(false).contains("Per chest"), card(false));
        chat("  CHEST LOCKPICKED ");
        now = now.plusSeconds(4);
        game.ticks(20);
        assertEquals(1, value(ChestLoot.CHESTS), "an opening without a reward line is not counted");
    }

    @Test
    void structureChestsAreAChoice() {
        chestSaying("  LOOT CHEST COLLECTED ", "Goblin Egg", "FTX 3070");
        assertEquals(0, value(ChestLoot.CHESTS));
        assertEquals(1, value(ChestLoot.PARTS), "the part is in the inventory all the same");
        game.kernel().settings().set(ChestLoot.STRUCTURE, true);
        chestSaying("  LOOT CHEST COLLECTED ", "Goblin Egg");
        assertEquals(1, value(ChestLoot.CHESTS));
    }

    @Test
    void robotPartsUntilTheProfessorTakesThem() {
        chest("FTX 3070", "Control Switch");
        chest("FTX 3070");
        assertEquals(2, value(ChestLoot.PARTS));
        assertTrue(card(false).contains("Robot parts ×3") && card(false).contains("2/6"), card(false));
        assertTrue(card(true).contains("Missing Synthetic Heart"));
        chat("[NPC] Professor Robot: Thanks for bringing me the FTX 3070! Bring me 5 more components to fix the giant!");
        assertEquals(2, value(ChestLoot.PARTS), "one of two is left");
        chat("[NPC] Professor Robot: Thanks for bringing me the Control Switch! Bring me 4 more components to fix the giant!");
        assertEquals(1, value(ChestLoot.PARTS));
        for (String part : List.of("Robotron Reflector", "Superlite Motor", "Electron Transmitter")) {
            chat("[NPC] Professor Robot: Thanks for bringing me the " + part + "! Bring me one more component to fix the giant!");
        }
        chest("Synthetic Heart");
        assertEquals(2, value(ChestLoot.PARTS));
        chat("[NPC] Professor Robot: You've brought me all of the components!");
        assertEquals("Control Switch, Electron Transmitter, Robotron Reflector, Superlite Motor, Synthetic Heart",
                values.get(ChestLoot.PARTS_MISSING).orElseThrow(), "the last one is the one not named");
    }

    @Test
    void inventoryAndSacksSettleTheParts() {
        chest("FTX 3070");
        var stock = values.publish(SackStock.STOCK);
        stock.set(new SackStock(List.of(new SackStock.Entry("FTX 3070", Optional.of("FTX"), 0, true, 1))));
        assertEquals(0, value(ChestLoot.PARTS), "sold or used since");
        game.kernel().events().post(new InventorySnapshot(Map.of(3, item("FTX", "FTX 3070", 1), 4, item("H", "Synthetic Heart", 1))));
        assertEquals(2, value(ChestLoot.PARTS));
        stock.set(new SackStock(List.of()));
        game.kernel().events().post(new InventorySnapshot(Map.of(0, item("X", "Stone", 1))));
        assertEquals(1, value(ChestLoot.PARTS), "what a chest gave counts where nothing says otherwise");
        stock.close();
    }

    @Test
    void sessionAndPartsOutliveAWarpAndStayWithTheProfile() {
        chest("FTX 3070", "Goblin Egg");
        game.ticks(20);
        assertTrue(values.get(ChestLoot.RECENT).orElseThrow());
        game.warp("mini2B", "hub", "Apple", PROFILE);
        game.warp("mini3C", MiningTab.CRYSTAL_HOLLOWS, "Apple", PROFILE);
        assertEquals(1, value(ChestLoot.CHESTS));
        assertEquals(152_000, value(ChestLoot.COINS));
        assertEquals(1, value(ChestLoot.PARTS));
        assertFalse(values.get(ChestLoot.RECENT).orElseThrow(), "arriving is not opening");
        game.warp("mini4D", MiningTab.CRYSTAL_HOLLOWS, "Pear", OTHER);
        assertEquals(0, value(ChestLoot.CHESTS));
        assertEquals(0, value(ChestLoot.PARTS));
    }

    @Test
    void restsAndResets() {
        chest("Goblin Egg");
        now = now.plusMillis(ChestLoot.RECENT_MILLIS);
        game.ticks(20);
        assertFalse(values.get(ChestLoot.RECENT).orElseThrow());
        game.services().triggers().fire(Id.of("mining.chests_reset"), Map.of());
        assertEquals(0, value(ChestLoot.CHESTS));
        assertEquals(1, value(ChestLoot.CHESTS_TOTAL));
        assertEquals(Element.EMPTY, ChestLoot.content(values));
        assertTrue(card(true).contains("All time"));
    }

    @Test
    void hardStoneFromTheCompactorCountsBetweenChests() {
        game.prices().bazaar("ENCHANTED_HARD_STONE", 2_000, 1_500);
        chat("COMPACT! You found an Enchanted Hard Stone!");
        assertEquals(0L, values.get(ChestLoot.COINS).orElse(0L));
        chestSaying("CHEST LOCKPICKED", "Fine Ruby Gemstone");
        long chest = values.get(ChestLoot.COINS).orElseThrow(), each = values.get(ChestLoot.PER_CHEST).orElseThrow();
        chat("COMPACT! You found an Enchanted Hard Stone!");
        chat("COMPACT! You found an Enchanted Hard Stone!");
        assertTrue(values.get(ChestLoot.COINS).orElseThrow() > chest);
        assertEquals(each, values.get(ChestLoot.PER_CHEST).orElseThrow());
        assertTrue(ChestLoot.content(values).toString().contains("Enchanted Hard Stone ×2"));
    }

    @Test
    void pausedTrackersCountNothing() {
        var trackers = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class);
        trackers.setPaused(true);
        chestSaying("CHEST LOCKPICKED", "Fine Ruby Gemstone");
        assertEquals(0L, values.get(ChestLoot.CHESTS).orElse(0L));
        trackers.setPaused(false);
        chestSaying("CHEST LOCKPICKED", "Fine Ruby Gemstone");
        assertEquals(1L, values.get(ChestLoot.CHESTS).orElseThrow());
    }

    private double coins() {
        return game.kernel().services().get(Trackers.class).tracker(Id.of("mining_chest_loot")).session("coins");
    }

    @Test
    void coinsAtThePriceOfTheMomentForTheEarnings() {
        chest("Goblin Egg", "Treasurite", "⸕ Rough Amber Gemstone x24");
        assertEquals(2_240, coins());
        game.prices().bazaar("GOBLIN_EGG", 9_000, 8_000);
        chest("Goblin Egg");
        assertEquals(10_240, coins(), "what was earned stays earned");
        game.kernel().settings().set(GemProfit.LOOT_GEMS, true);
        chest("⸕ Rough Amber Gemstone x24", "Goblin Egg");
        assertEquals(18_240, coins(), "Gemstone profit counts these gems now");
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("mining.gem_profit.enabled", true), false);
        game.kernel().features().refresh();
        chest("⸕ Rough Amber Gemstone x24");
        assertEquals(18_480, coins(), "Gemstone profit is off and counts nothing");
    }

    @Test
    void gemsCountHereWhileGemstoneProfitDoesNotRun(@TempDir Path other) {
        game = MiningAlone.game(other, () -> now, "mining.chest_loot");
        game.warp("mini1A", MiningTab.CRYSTAL_HOLLOWS, "Apple", PROFILE);
        game.prices().bazaar("ROUGH_AMBER_GEM", 12, 10);
        game.kernel().settings().set(GemProfit.LOOT_GEMS, true);
        chest("⸕ Rough Amber Gemstone x24");
        assertEquals(240, coins(), "switched on, but not running");
    }
}
