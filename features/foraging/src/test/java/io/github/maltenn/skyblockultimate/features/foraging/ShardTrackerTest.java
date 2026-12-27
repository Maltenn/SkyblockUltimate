package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.ShardTracker.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShardTrackerTest {
    private static final String HUNT = "You caught x2 Cinderbat Shards!";
    private static final String FISH = "GOOD CATCH! You caught a Water Snake Shard!";
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private final List<Map<String, Object>> gains = new ArrayList<>();
    private final List<Map<String, Object>> transfers = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.shards"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_shards"));
        game.services().triggers().listen(Id.of("foraging.shard_gained"), gains::add);
        game.services().triggers().listen(Id.of("foraging.shard_sent"), transfers::add);
        game.prices().bazaar("SHARD_CINDER_BAT", 60_000, 50_000).bazaar("SHARD_WATER_SNAKE", 12000, 10000);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "foraging_2", null));
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void toggle(boolean on) {
        settings.set(Setting.toggle("foraging.shards.enabled", true), on);
        game.kernel().features().refresh();
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private <T> T get(ValueKey<T> key) {
        return values.get(key).orElseThrow();
    }

    @Test void islandsAndPrices() {
        assertEquals(Element.EMPTY, ShardCard.render(values));
        assertTrue(ShardCard.render(ShardCard.widget().previewReader()).toString().contains("1.2M"));
        chat(HUNT);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        chat(FISH);
        chat("LOOT SHARE You received 3 Beetle Shards for assisting Blue!");
        assertEquals(6L, get(SESSION));
        assertEquals(6L, get(TOTAL));
        assertEquals(3L, get(KINDS));
        assertEquals(2, tracker.session("src_hunt"));
        assertEquals(1, tracker.session("src_fishing"));
        assertEquals(3, tracker.total("src_loot_share"));
        assertEquals(110000L, get(COINS));
        assertEquals(3L, get(UNPRICED));
        assertEquals(-1L, gains.getLast().get("value"));
        assertTrue(values.get(LAST_VALUE).isEmpty());
        assertEquals("Cinderbat", get(TOP));
        settings.set(SORT, "recent");
        assertEquals("Beetle", get(TOP));
        settings.set(SORT, "value");
        String card = ShardCard.render(values).toString();
        assertTrue(card.contains("110k+") && card.contains("no price") && card.contains("loot share"), card);
        settings.set(PRICE_SOURCE, "sell_order");
        assertEquals(132000L, get(COINS));
        game.prices().bazaar("SHARD_CINDER_BAT", 70000, 50000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(152000L, get(COINS));
        settings.set(PRICE_SOURCE, "none");
        assertTrue(values.get(COINS).isEmpty());
        assertTrue(values.get(UNPRICED).isEmpty());
        assertFalse(ShardCard.render(values).toString().contains("?"));
        assertEquals(3, gains.size());
        settings.set(SORT, "count");
        settings.set(ROWS, 1L);
        settings.set(LIFETIME_ROW, false);
        assertEquals("Beetle", get(TOP));
        assertEquals(1, get(ShardCard.KEY).rows().size());
        assertFalse(ShardCard.render(values).toString().contains("total"));
    }

    @Test void triggersRatesRestoreAndReset() {
        chat(HUNT);
        chat("CAPTURE! You caught a Cinderbat and gained 2x Cinderbat Shard!");
        assertEquals(List.of(Map.of("name", "Cinderbat", "id", "SHARD_CINDER_BAT", "source", "hunt",
                "count", 2L, "value", 100000L, "first_ever", true, "session_count", 2L, "total", 2L)), gains);
        now = now.plusSeconds(59);
        chat(HUNT);
        assertTrue(values.get(RATE).isEmpty());
        assertTrue(values.get(COINS_RATE).isEmpty());
        now = now.plusSeconds(1);
        chat(HUNT);
        assertEquals(false, gains.getLast().get("first_ever"));
        assertEquals(3, gains.size());
        assertEquals(360.0, get(RATE));
        assertEquals(360.0, get(ShardCard.KEY).rows().getFirst().hourly());
        assertEquals(18000000L, get(COINS_RATE));
        assertEquals(2.0, get(PER_CATCH));
        assertEquals(30.0, get(GAP));
        assertNotEquals(Element.EMPTY, ShardCard.render(values));
        toggle(false);
        assertEquals(Element.EMPTY, ShardCard.render(values));
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(SESSION).isEmpty());
        toggle(true);
        assertEquals(6L, get(TOTAL));
        assertEquals(6L, get(SESSION));
        assertEquals(300000L, get(COINS));
        assertEquals(30.0, get(GAP));
        game.services().triggers().fire(Id.of("foraging.shards_reset"), Map.of());
        assertEquals(0L, get(SESSION));
        assertEquals(6L, get(TOTAL));
        assertTrue(values.get(LAST).isEmpty());
        assertEquals(Element.EMPTY, ShardCard.render(values));
        chat(HUNT);
        assertEquals(false, gains.getLast().get("first_ever"));
        assertTrue(values.get(GAP).isEmpty());
    }

    @Test void sourceControls() {
        String fusion = "FUSION! You obtained Cinderbat Shard x2!";
        String sent = "You sent 6 Cinderbat Shards to your Hunting Box.";
        chat(sent);
        assertEquals(6L, get(SENT));
        assertEquals(List.of(Map.of("name", "Cinderbat", "id", "SHARD_CINDER_BAT", "count", 6L)), transfers);
        settings.set(TRACK_SENT, false);
        chat(sent);
        assertEquals(1, transfers.size());
        settings.set(Setting.toggle("foraging.shards.hunt", true), false);
        chat(HUNT);
        settings.set(IGNORE, "Mossybit, water SNAKE ");
        chat(FISH);
        chat(fusion);
        assertTrue(gains.isEmpty());
        assertEquals(0L, get(SESSION));
        settings.set(COUNT_FUSION, true);
        chat(fusion);
        assertEquals(2L, get(SESSION));
        assertEquals("fusion", get(LAST_SOURCE));
        assertTrue(values.get(PER_CATCH).isEmpty());
    }

    @Test void localAlert() {
        var line = ValueKey.of("sbu.alert.line", String.class);
        settings.set(ALERT_VALUE, 100000L);
        settings.set(ALERT_SOUND, true);
        chat(FISH);
        assertTrue(values.get(line).isEmpty());
        chat(HUNT);
        game.ticks(2);
        assertEquals("Cinderbat Shard ×2 · 100k coins", get(line));
        assertEquals(1L, get(ValueKey.of("sbu.alert.line_count", Long.class)));
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test void profiles() {
        String first = "Profile ID: 11111111-1111-1111-1111-111111111111";
        chat(first);
        chat(HUNT);
        chat("Profile ID: 22222222-2222-2222-2222-222222222222");
        assertEquals(0L, get(TOTAL));
        assertTrue(values.get(LAST).isEmpty());
        chat(HUNT);
        assertEquals(true, gains.getLast().get("first_ever"));
        chat(first);
        assertEquals(2L, get(TOTAL));
        assertEquals(0L, get(SESSION));
        chat(HUNT);
        assertEquals(false, gains.getLast().get("first_ever"));
    }

    @Test void aTotalFromBeforeTheIdWasKnownGoesOn() {
        tracker.setLabel("known", "SHARD_BAT,SHARD_BOGGED");
        tracker.replace("n_shard_bogged", 40);
        chat("You caught x2 Bogged Shards!");
        assertEquals(42L, gains.getLast().get("total"));
        assertEquals(2L, gains.getLast().get("session_count"));
        assertEquals(false, gains.getLast().get("first_ever"));
        chat("You caught x3 Bogged Shards!");
        assertEquals(45L, gains.getLast().get("total"));
        assertEquals("SHARD_BAT,SHARD_SEA_ARCHER", tracker.label("known").orElseThrow());
    }

    private void valuation(Valuation next) {
        game.prices().valuation(next);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    @Test void countsOnlyWhereShardsHaveNoNpcPrice() {
        settings.set(ALERT_VALUE, 1L);
        valuation(Valuation.NPC);
        chat(FISH);
        chat(HUNT);
        assertEquals(3L, get(SESSION));
        assertTrue(values.get(COINS).isEmpty() && values.get(UNPRICED).isEmpty() && values.get(LAST_VALUE).isEmpty());
        assertEquals(-1L, gains.getLast().get("value"));
        assertTrue(values.get(ValueKey.of("sbu.alert.line", String.class)).isEmpty());
        assertEquals("Cinderbat", get(TOP), "most caught first");
        String card = ShardCard.render(values).toString();
        assertFalse(card.contains("coins") || card.contains("no price"), card);
        game.prices().npc("SHARD_WATER_SNAKE", 7);
        valuation(Valuation.NPC);
        assertEquals(7L, get(COINS));
        assertEquals(2L, get(UNPRICED));
        assertEquals("Water Snake", get(TOP));
        assertTrue(ShardCard.render(values).toString().contains("7+"));
        valuation(Valuation.MARKET);
        assertEquals(110000L, get(COINS));
    }

    @Test void aSavedSourceAndAWarpWithALateProfile() {
        valuation(Valuation.NPC);
        chat(HUNT);
        // The warp as the server sends it: a new connection first, the profile lines later.
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "foraging_2", null));
        chat(HUNT);
        assertTrue(values.get(COINS).isEmpty());
        chat("Profile ID: 11111111-1111-1111-1111-111111111111");
        chat(HUNT);
        assertTrue(values.get(COINS).isEmpty());
        game.kernel().settings().loadJson("{\"_version\":1,\"foraging.shards.price_source\":\"insta_sell\"}");
        valuation(Valuation.NPC);
        assertEquals(50_000L * get(SESSION), get(COINS));
    }

    @Test void theResetCommandClearsTheListToo() {
        chat(HUNT);
        chat("You sent 6 Cinderbat Shards to your Hunting Box.");
        tracker.resetSession();
        chat(FISH);
        assertEquals(1L, get(SESSION));
        assertEquals(1L, get(KINDS));
        assertEquals(10_000L, get(COINS));
        assertEquals(0L, get(SENT));
        tracker.resetSession();
        game.ticks(20);
        assertEquals(0L, get(SESSION));
        assertTrue(values.get(COINS).isEmpty());
        assertEquals(Element.EMPTY, ShardCard.render(values));
        assertEquals(1, tracker.total("n_shard_water_snake"));
    }

    private static SkyblockItem tool(String id, String type) {
        return new SkyblockItem(id, java.util.Optional.empty(), id, List.of(), 1, java.util.Optional.empty(), type, false,
                java.util.Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), java.util.Optional.empty(), Map.of());
    }

    private void gain(String id, int count) {
        game.kernel().events().post(new ItemGained(id, id, id, count));
    }

    private void sacks(int seconds, String row) {
        game.accept(new Facts.Chat(GameText.of("[Sacks] +1 item. (Last " + seconds + "s.)"), false, List.of(row)));
    }

    @Test void whatElseComesInWithAHuntingToolCounts() {
        game.prices().bazaar("SEA_LUMIES", 3000, 2000).name("SEA_LUMIES", "Sea Lumies").npc("SOMETHING", 5);
        var held = values.publish(SkyblockValues.HELD_ITEM);
        gain("SEA_LUMIES", 9);
        assertEquals(0L, get(ITEM_COUNT), "no tool, no hunt");
        held.set(tool("ENTANGLER_LASSO", "LASSO"));
        gain("SEA_LUMIES", 3);
        gain("SOMETHING", 2);
        gain("ATTRIBUTE_SHARD", 1);
        gain("BASIC_FISHING_NET", 1);
        assertEquals(5L, get(ITEM_COUNT));
        assertEquals(6010L, get(ITEM_COINS));
        assertEquals(Element.EMPTY, ShardCard.render(values), "waits for the first shard");
        chat(HUNT);
        assertEquals(100_000L, get(COINS));
        assertEquals(106_010L, get(HUNT_COINS));
        String card = ShardCard.render(values).toString();
        assertTrue(card.contains("Other drops") && card.contains("106k") && !card.contains("SEA_LUMIES"), card);
        now = now.plusSeconds(5);
        sacks(5, "+4 Sea Lumies (Fishing Sack)");
        assertEquals(9L, get(ITEM_COUNT));
        sacks(5, "-2 Sea Lumies (Fishing Sack)");
        game.kernel().events().post(new ItemLost("SOMETHING", "SOMETHING", "SOMETHING", 64));
        assertEquals(5L, get(ITEM_COUNT));
        assertEquals(10_000L, get(ITEM_COINS));

        held.set(tool("TREECAPITATOR_AXE", "AXE"));
        now = now.plusSeconds(1);
        gain("SEA_LUMIES", 50);
        held.set(tool("ENTANGLER_LASSO", "LASSO"));
        now = now.plusSeconds(5);
        sacks(30, "+500 Sea Lumies (Fishing Sack)");
        assertEquals(5L, get(ITEM_COUNT), "chopped in between");
        held.clear();
        now = now.plusSeconds(9);
        gain("SEA_LUMIES", 1);
        now = now.plusSeconds(2);
        gain("SEA_LUMIES", 1);
        assertEquals(6L, get(ITEM_COUNT));

        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "foraging_3", null));
        assertEquals(6L, get(ITEM_COUNT));
        settings.set(ITEMS, false);
        assertEquals(0L, get(ITEM_COUNT));
        assertEquals(get(COINS), get(HUNT_COINS));
        settings.set(ITEMS, true);
        tracker.resetSession();
        game.ticks(20);
        assertEquals(0L, get(ITEM_COUNT));
        assertTrue(values.get(HUNT_COINS).isEmpty());
    }

    /** Storing a full inventory or selling from the sacks also makes a sack message. */
    @Test void aMenuFillsAndEmptiesSacksWithoutAHunt() {
        game.prices().bazaar("SEA_LUMIES", 3000, 2000).name("SEA_LUMIES", "Sea Lumies");
        values.publish(SkyblockValues.HELD_ITEM).set(tool("ENTANGLER_LASSO", "LASSO"));
        gain("SEA_LUMIES", 3);
        now = now.plusSeconds(60);
        game.accept(new Facts.MenuOpened(1, GameText.of("Sack of Sacks"), 54));
        sacks(5, "+3 Sea Lumies (Fishing Sack)");
        game.accept(new Facts.MenuClosed(1));
        now = now.plusSeconds(4);
        sacks(5, "+640 Sea Lumies (Fishing Sack)");
        assertEquals(3L, get(ITEM_COUNT), "stored, not found");
        sacks(5, "-640 Sea Lumies (Fishing Sack)");
        assertEquals(3L, get(ITEM_COUNT), "sold, still earned");
        now = now.plusSeconds(30);
        sacks(5, "+4 Sea Lumies (Fishing Sack)");
        assertEquals(7L, get(ITEM_COUNT));
    }

    @Test void aResetAlsoClearsLootWithoutAShard() {
        values.publish(SkyblockValues.HELD_ITEM).set(tool("ENTANGLER_LASSO", "LASSO"));
        gain("SEA_LUMIES", 3);
        assertEquals(3L, get(ITEM_COUNT));
        tracker.resetSession();
        assertEquals(0L, get(ITEM_COUNT));
    }

    @Test void aPauseOfTheTrackersStopsTheCountButNotTheNews() {
        var trackers = game.kernel().services().get(Trackers.class);
        chat(HUNT);
        long coins = get(COINS);
        trackers.setPaused(true);
        now = now.plusSeconds(5);
        chat(HUNT);
        chat(FISH);
        assertEquals(2, get(SESSION));
        assertEquals(coins, get(COINS));
        assertEquals(2, tracker.total("all"));
        assertEquals(3, gains.size(), "the lists that follow a hunt still hear of it");
        assertEquals(10_000L, gains.getLast().get("value"));
        trackers.setPaused(false);
        now = now.plusSeconds(5);
        chat(HUNT);
        assertEquals(4, get(SESSION));
        assertEquals(4, tracker.total("all"));
    }

    @Test void onlyAFoundShardIsIncomeAndOnlyOnce() {
        settings.set(COUNT_FUSION, true);
        chat(HUNT);
        game.ticks(1);
        assertEquals(100_000, tracker.session("coins"));
        chat("You sent 6 Cinderbat Shards to your Hunting Box.");
        chat("FUSION! You obtained Cinderbat Shard x2!");
        game.ticks(1);
        assertEquals(4L, get(SESSION));
        assertEquals(100_000, tracker.session("coins"), "bought, moved or fused is no income");
        chat("LOOT SHARE You received 3 Beetle Shards for assisting Blue!");
        game.ticks(1);
        assertEquals(100_000, tracker.session("coins"), "no price is unknown");
    }
}
