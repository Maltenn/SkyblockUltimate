package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WoodRateTest {
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("galatea");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void xp(String skill) {
        var empty = OptionalDouble.empty();
        game.kernel().events().post(new SkillXpGained(skill, 15, empty, empty, empty));
    }

    private void fig(int count) {
        game.kernel().events().post(new InventorySnapshot(count == 0 ? Map.of()
                : Map.of(0, WoodsTest.stack("FIG_LOG", count))));
    }

    private List<Map<String, Object>> listen(String trigger) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging." + trigger), events::add);
        return events;
    }

    private void header(String rate, Tone tone) {
        var card = (Element.Box) WoodCard.render(values);
        assertEquals(Ui.header("Wood", Ui.value(rate, tone)), ((Element.Flow) card.child()).children().getFirst());
    }

    @Test
    void sessionAndMergedGains() {
        var gains = listen("logs_gained");
        assertEquals(Element.EMPTY, WoodCard.render(values));
        xp("Foraging");
        fig(0);
        fig(12);
        fig(64);
        assertEquals(64L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        assertEquals(64L, values.get(Id.of("foraging.logs_session_fig")).orElseThrow());
        assertEquals("fig", values.get(WoodRate.WOOD_TYPE).orElseThrow());
        assertEquals(15.0 / 64, values.get(WoodRate.XP_PER_LOG).orElseThrow());
        assertEquals(3840L, values.get(WoodRate.LOGS_PER_HOUR_LIVE).orElseThrow());
        header("3.8k logs/h", Tone.NEUTRAL);
        advance(1);
        assertEquals(List.of(Map.of("type", "fig", "source", "inventory", "session", 64L, "count", 64L)), gains);
        game.accept(new Facts.Chat(GameText.of("TIMBER! You felled the entire Fig Tree!"), false));
        assertEquals(64.0, values.get(WoodRate.LOGS_PER_TREE).orElseThrow());
    }

    @Test
    void guardedRiseAndCompaction() {
        fig(0);
        fig(64);
        assertEquals(0L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        xp("foraging");
        game.kernel().events().post(new InventorySnapshot(Map.of(1, WoodsTest.stack("ENCHANTED_FIG_LOG", 1),
                2, WoodsTest.stack("FIG_LOG", 5))));
        assertEquals(101L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
    }

    /** The inventory is only read with menus closed, so the first reading after one holds what came out of it. */
    @Test
    void logsTakenOutOfAMenuAreNotChopped() {
        xp("Foraging");
        fig(10);
        game.accept(new Facts.MenuOpened(1, GameText.of("Ender Chest (1/9)"), 54));
        game.accept(new Facts.MenuClosed(1));
        fig(64);
        assertEquals(0L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        fig(70);
        assertEquals(6L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
    }

    @Test
    void axeGuardAndClassicWoodsInThePark() {
        location("foraging_1");
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(new SkyblockItem("TREECAPITATOR", Optional.empty(), "Treecapitator", List.of(), 1,
                Optional.empty(), "AXE", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
                List.of(), Optional.empty(), Map.of()));
        fig(0);
        game.kernel().events().post(new InventorySnapshot(Map.of(0, WoodsTest.stack("LOG:1", 3),
                1, WoodsTest.stack("LOG_2:1", 5))));
        assertEquals(3L, values.get(Id.of("foraging.logs_session_spruce")).orElseThrow());
        assertEquals(5L, values.get(Id.of("foraging.logs_session_dark_oak")).orElseThrow());
        settings.set(WoodRate.AXE_GUARD, false);
        fig(10);
        assertEquals(8L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        advance(21);
        header("1.4k logs/h · paused", Tone.NEUTRAL);
        held.clear();
        assertEquals(Element.EMPTY, WoodCard.render(values));
    }

    @Test
    void delayedSackRowsAndToggle() {
        var gains = listen("logs_gained");
        var message = new ChatReceived("[Sacks] +322 items, -10 items. (Last 30s.)",
                List.of("+320 Fig Log (Foraging Sack)\n+2 Enchanted Fig Log (Foraging Sack)",
                        "-10 Fig Log (Foraging Sack)", "and 2 other items"));
        xp("Foraging");
        advance(25);
        game.kernel().events().post(message);
        settings.set(WoodRate.COUNT_SACKS, false);
        game.kernel().events().post(message);
        advance(1);
        assertEquals(630L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        assertEquals("sacks", gains.getFirst().get("source"));
    }

    @Test
    void pauseOnceAfterActiveMinuteAndKeepForagingXp() {
        var pauses = listen("wood_paused");
        settings.set(WoodRate.AXE_ONLY, false);
        fig(0);
        xp("Foraging");
        advance(60);
        xp("Foraging");
        fig(20);
        assertEquals(1800L, values.get(WoodRate.XP_PER_HOUR).orElseThrow());
        xp("Combat");
        assertEquals(1800L, values.get(WoodRate.XP_PER_HOUR).orElseThrow());
        advance(21);
        advance(1);
        assertEquals(1, pauses.size());
        assertTrue(values.get(WoodRate.LOGS_PER_HOUR_LIVE).isEmpty());
        assertTrue(values.get(WoodRate.WOOD_PAUSED).orElseThrow());
        String card = WoodCard.render(values).toString();
        assertTrue(card.contains("paused"), card);
        header("878 logs/h · paused", Tone.NEUTRAL);
        settings.set(WoodRate.AXE_ONLY, true);
        assertEquals(Element.EMPTY, WoodCard.render(values));
    }

    @Test
    void milestonesGoalAndMovingPrices() {
        var milestones = listen("wood_milestone");
        var goals = listen("wood_goal");
        settings.set(WoodRate.MILESTONE_EVERY, 100L);
        settings.set(WoodRate.GOAL, 200L);
        settings.set(WoodRate.GOAL_TYPE, "fig");
        game.prices().bazaar("FIG_LOG", 4, 2).npc("FIG_LOG", 1);
        xp("Foraging");
        fig(0);
        fig(100);
        assertEquals(List.of(Map.of("type", "fig", "session", 100L)), milestones);
        advance(60);
        assertEquals(60L, values.get(WoodRate.WOOD_GOAL_SECONDS).orElseThrow());
        assertEquals(12_000L, values.get(WoodRate.WOOD_COINS_PER_HOUR).orElseThrow());
        settings.set(WoodRate.PRICE_SOURCE, "sell_order");
        assertEquals(24_000L, values.get(WoodRate.WOOD_COINS_PER_HOUR).orElseThrow());
        settings.set(WoodRate.PRICE_SOURCE, "npc");
        assertEquals(6000L, values.get(WoodRate.WOOD_COINS_PER_HOUR).orElseThrow());
        xp("Foraging");
        fig(200);
        fig(201);
        assertEquals(List.of(Map.of("type", "fig", "session", 200L, "seconds", 60L)), goals);
        assertTrue(values.get(WoodRate.WOOD_GOAL_SECONDS).isEmpty());
        header("6.1k logs/h", Tone.SUCCESS);
    }

    @Test
    void profileSwitchDiscardsOldSessionAndBaseline() {
        settings.set(WoodRate.GUARD_SECONDS, 0L);
        fig(0);
        fig(10);
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        fig(40);
        assertEquals(0L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        assertTrue(values.get(WoodRate.LOGS_PER_HOUR_LIVE).isEmpty());
        fig(41);
        assertEquals(1L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
    }

    @Test
    void travelReactivationAndReset() {
        settings.set(WoodRate.GUARD_SECONDS, 0L);
        fig(0);
        fig(10);
        location("foraging_1");
        fig(30);
        assertEquals(10L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        assertTrue(values.get(WoodRate.LOGS_PER_HOUR_LIVE).isEmpty());
        fig(40);
        location("garden");
        assertTrue(values.get(WoodRate.LOGS_SESSION).isEmpty());
        location("hub");
        fig(60);
        assertEquals(20L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_wood")).resetSession();
        advance(1);
        assertEquals(Element.EMPTY, WoodCard.render(values));
        assertTrue(values.get(WoodRate.WOOD_TYPE).isEmpty());
    }

    private void valuation(Valuation next) {
        game.prices().valuation(next);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    private void cut() {
        xp("Foraging");
        fig(0);
        fig(100);
        advance(60);
    }

    @Test
    void automaticFollowsTheProfileAndAChoiceWins() {
        game.prices().bazaar("FIG_LOG", 4, 2).npc("FIG_LOG", 1);
        cut();
        assertEquals("insta_sell", values.get(WoodRate.WOOD_PRICE_SOURCE).orElseThrow());
        assertEquals(12_000L, values.get(WoodRate.WOOD_COINS_PER_HOUR).orElseThrow());
        valuation(Valuation.NPC);
        assertEquals("npc", values.get(WoodRate.WOOD_PRICE_SOURCE).orElseThrow());
        assertEquals(6000L, values.get(WoodRate.WOOD_COINS_PER_HOUR).orElseThrow());
        assertEquals("auto", settings.get(WoodRate.PRICE_SOURCE));
        settings.set(WoodRate.PRICE_SOURCE, "sell_order");
        assertEquals("sell_order", values.get(WoodRate.WOOD_PRICE_SOURCE).orElseThrow());
        assertEquals(24_000L, values.get(WoodRate.WOOD_COINS_PER_HOUR).orElseThrow());
        game.kernel().settings().loadJson("{\"_version\":1,\"foraging.wood_rate.price_source\":\"insta_sell\"}");
        valuation(Valuation.NPC);
        assertEquals(12_000L, values.get(WoodRate.WOOD_COINS_PER_HOUR).orElseThrow());
        settings.reset(WoodRate.PRICE_SOURCE);
        valuation(Valuation.MARKET);
        assertEquals(12_000L, values.get(WoodRate.WOOD_COINS_PER_HOUR).orElseThrow());
    }

    @Test
    void aWoodWithoutAnNpcPriceIsUnknownAlsoAfterAWarp() {
        settings.set(WoodRate.AXE_ONLY, false);
        game.prices().bazaar("FIG_LOG", 4, 2).npc("FIG_LOG", 0).bazaar("MANGROVE_LOG", 9, 8).npc("MANGROVE_LOG", 1);
        valuation(Valuation.NPC);
        cut();
        assertTrue(values.get(WoodRate.WOOD_COINS_PER_HOUR).isEmpty(), "no silent market price");
        assertTrue(!WoodCard.render(values).toString().contains("Profit/h"));
        xp("Foraging");
        game.kernel().events().post(new InventorySnapshot(Map.of(0, WoodsTest.stack("FIG_LOG", 100),
                1, WoodsTest.stack("MANGROVE_LOG", 50))));
        long coins = values.get(WoodRate.WOOD_COINS_PER_HOUR).orElseThrow();
        assertTrue(coins > 0);
        String wood = WoodCard.render(values).toString();
        assertTrue(wood.contains("Profit/h") && wood.contains("text=" + WoodCard.number(coins) + "+,"), wood);
        // The warp as the server sends it: a new connection first, the profile lines later.
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("foraging_2");
        assertEquals("npc", values.get(WoodRate.WOOD_PRICE_SOURCE).orElseThrow());
        game.warp("mini3", "foraging_2", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        assertEquals("npc", values.get(WoodRate.WOOD_PRICE_SOURCE).orElseThrow());
    }

    private double coins() {
        return game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_wood")).session("coins");
    }

    private void sack(String row) {
        game.kernel().events().post(new ChatReceived("[Sacks] +1 item. (Last 5s.)", List.of(row)));
    }

    /** Prices of 2026-12-27: raw logs sell for next to nothing and are offered for twice what the wood is worth. */
    @Test
    void logsCountAsTheEnchantedLogTheyAreSoldAs() {
        var prices = game.prices().npc("MANGROVE_LOG", 14).bazaar("MANGROVE_LOG", 24, 2.7)
                .bazaar("ENCHANTED_MANGROVE_LOG", 3_200, 2_928)
                .npc("LOG", 2).bazaar("LOG", 34.2, 1.4).bazaar("ENCHANTED_OAK_LOG", 2_672, 1_600)
                .npc("HELIX_LOG", 20).bazaar("HELIX_LOG", 30, 16.3);
        assertEquals(18.3, SellSource.log(prices, Woods.byType("mangrove"), "insta_sell").getAsDouble(), 1e-9);
        assertEquals(16.7, SellSource.log(prices, Woods.byType("oak"), "sell_order").getAsDouble(), 1e-9);
        assertEquals(20, SellSource.log(prices, Woods.byType("helix"), "insta_sell").getAsDouble());
        assertEquals(14, SellSource.log(prices, Woods.byType("mangrove"), "npc").getAsDouble());
        assertTrue(SellSource.log(prices, Woods.byType("fig"), "insta_sell").isEmpty());
        xp("Foraging");
        fig(0);
        game.prices().bazaar("ENCHANTED_FIG_LOG", 4_000, 3_296).bazaar("FIG_LOG", 25, 10.9);
        fig(10);
        assertEquals(206, coins(), 1e-9);
    }

    @Test
    void coinsStayAtThePriceOfTheMomentAndMovedLogsAddNone() {
        game.prices().bazaar("FIG_LOG", 4, 2);
        xp("Foraging");
        fig(0);
        fig(10);
        assertEquals(20, coins());
        game.prices().bazaar("FIG_LOG", 40, 20);
        fig(11);
        assertEquals(40, coins());
        game.accept(new Facts.MenuOpened(1, GameText.of("Large Foraging Sack"), 54));
        game.accept(new Facts.MenuClosed(1));
        fig(0);
        sack("+11 Fig Log (Foraging Sack)");
        assertEquals(40, coins(), "moved, not chopped");
        now = now.plusSeconds(10);
        xp("Foraging");
        game.accept(new Facts.MenuOpened(2, GameText.of("Your Bazaar Orders"), 36));
        game.accept(new Facts.MenuClosed(2));
        sack("+640 Fig Log (Foraging Sack)");
        assertEquals(40, coins(), "bought, not chopped");
        now = now.plusSeconds(20);
        xp("Foraging");
        sack("+2 Fig Log (Foraging Sack)");
        assertEquals(80, coins());
        game.kernel().services().get(Trackers.class).setPaused(true);
        fig(9);
        assertEquals(80, coins());
        game.kernel().services().get(Trackers.class).setPaused(false);
    }

    @Test
    void ordersClaimedRightBeforeAWarpAreNoWood() {
        String id = "691d6a3b-23ea-4541-80b5-771facc73b11";
        now = Instant.ofEpochMilli(1_800_000_000_000L);
        game.prices().bazaar("FIG_LOG", 4, 2);
        game.warp("mini2A", "hub", "Banana", id);
        game.accept(new Facts.MenuOpened(2, GameText.of("Your Bazaar Orders"), 36));
        game.accept(new Facts.MenuClosed(2));
        now = now.plusSeconds(4);
        game.warp("mini3A", "galatea", "Banana", id);
        xp("Foraging");
        sack("+640 Fig Log (Foraging Sack)");
        assertEquals(0, coins(), "bought in the Hub");
        now = now.plusSeconds(20);
        xp("Foraging");
        sack("+2 Fig Log (Foraging Sack)");
        assertEquals(4, coins());
    }

    @Test
    void woodWithoutAPriceAddsNoCoins() {
        xp("Foraging");
        fig(0);
        fig(10);
        assertEquals(10L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        assertEquals(0, coins());
    }
}
