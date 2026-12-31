package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.fishing.TreasureTracker.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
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

class TreasureTrackerTest {
    private static final String COINS = "\uE025 GREAT CATCH! You caught 133,431 Coins!";
    private static final String FISH = "GOOD CATCH! You caught 4x Enchanted Raw Fish!";
    private static final String PET = "OUTSTANDING CATCH! You caught a [Lvl 1] Squid!";
    private static final String DYE = "WOW! [MVP+] Finch found a Treasure Dye #12!";
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;
    private Tracker tracker;
    private ValuePublisher<Long> hook;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values = replay.kernel().services().get(Values.class);
        tracker = replay.services().trackers().tracker(Id.of("fishing_treasure"));
        hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        replay.prices().name("ENCHANTED_RAW_FISH", "Enchanted Raw Fish").npc("ENCHANTED_RAW_FISH", 10);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private List<Map<String, Object>> listen(String kind) {
        var events = new ArrayList<Map<String, Object>>();
        replay.services().triggers().listen(Id.of("fishing.treasure_" + kind), events::add);
        return events;
    }

    private void chat(String line) {
        replay.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void reel() {
        hook.set(8L);
        hook.set(9L);
        hook.clear();
    }

    private void pickup(int count) {
        replay.kernel().events().post(new ItemGained("DYE_TREASURE", "DYE_TREASURE", "Treasure Dye", count));
    }

    @Test
    void aPauseHoldsTheGainsAndNotTheStreak() {
        reel();
        chat(COINS);
        replay.services().trackers().setPaused(true);
        reel();
        chat(COINS);
        assertEquals(133_431, tracker.session("value"));
        assertEquals(1, tracker.total("great"));
        assertEquals(2, values.get(BEST_STREAK).orElseThrow());
    }

    @Test
    void gradesPricesAndRules() {
        replay.kernel().settings().set(STREAK_ALERT, 3L);
        var catches = listen("catch");
        var dyes = listen("dye");
        var streaks = listen("streak");
        replay.prices().lowestBin("DYE_TREASURE", 700).averageBin("DYE_TREASURE", 500, 400);
        reel();
        hook.set(7L);
        chat(COINS);
        assertEquals("GREAT · 133,431 Coins", values.get(LAST).orElseThrow());
        assertEquals(Map.of("grade", "GREAT", "item", "Coins", "count", 133431L, "value", 133431L,
                "dry_before", 0L, "streak", 1L), catches.getFirst());
        hook.clear();
        chat(FISH);
        reel();
        chat(PET);
        chat(PET);
        assertEquals(1, values.get(GOOD).orElseThrow());
        assertEquals(1, values.get(GREAT).orElseThrow());
        assertEquals(2, values.get(OUTSTANDING).orElseThrow());
        assertEquals(2, tracker.session("unpriced"));
        assertEquals(List.of(Map.of("streak", 3L, "best", 3L)), streaks);
        assertTrue(replay.alerts().contains("title Outstanding catch!"));
        chat(DYE);
        pickup(1);
        assertEquals(List.of(Map.of("treasures", 4L, "reels", 3L, "value", 700L, "source", "chat")), dyes);
        assertEquals(134171L, values.get(VALUE).orElseThrow());
        assertTrue(replay.alerts().contains("title Treasure Dye"));
        assertTrue(replay.alerts().contains("sound LEVEL_UP"));
    }

    @Test
    void quietInventoryDyeWithAverageFallback() {
        var dyes = listen("dye");
        replay.kernel().settings().set(ALERT_DYE, false);
        replay.kernel().settings().set(ALERT_OUTSTANDING, false);
        replay.prices().averageBin("DYE_TREASURE", 500, 400);
        chat(DYE);
        chat(PET);
        chat("WOW! Finch found a Cat Dye #1!");
        pickup(0);
        pickup(1);
        chat(DYE);
        assertEquals(1, dyes.size());
        assertEquals("item", dyes.getFirst().get("source"));
        assertEquals(500, values.get(VALUE).orElseThrow());
        assertTrue(replay.alerts().isEmpty(), replay.alerts().toString());
    }

    @Test
    void dryAlertsWaitForMissAndShareUsesMatchedReels() {
        var events = listen("dry");
        replay.kernel().settings().set(DRY_ALERT, 2L);
        reel();
        reel();
        assertTrue(events.isEmpty());
        now = now.plusSeconds(4);
        replay.ticks(40);
        assertEquals(List.of(Map.of("grade", "any", "reels", 2L)), events);
        chat(FISH);
        for (int i = 2; i < 19; i++) reel();
        assertTrue(values.get(SHARE).isEmpty());
        reel();
        chat(COINS);
        assertEquals(5.0, values.get(SHARE).orElseThrow());
        assertEquals(0, values.get(DRY).orElseThrow());
        assertEquals(20, values.get(DRY_OUTSTANDING).orElseThrow());
        assertEquals(1, events.size());
        reel();
        reel();
        reel();
        assertEquals(2, events.size());
    }

    @Test
    void resetsAndHud() {
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        reel();
        chat(FISH);
        assertNotEquals(Element.EMPTY, content(values));
        assertNotEquals(Element.EMPTY, content(widget().previewReader()));
        assertTrue(content(values).toString().contains("under 0.1% by now · 1 in 1M"), content(values).toString());
        replay.kernel().settings().set(SHOW_VALUE, false);
        assertFalse(content(values).toString().contains("Value"));
        tracker.resetSession();
        replay.ticks(20);
        assertEquals(0, values.get(SESSION).orElseThrow());
        assertEquals(1, values.get(TOTAL).orElseThrow());
        assertEquals(1, values.get(BEST_STREAK).orElseThrow());
        replay.kernel().settings().set(SHOW, "profile");
        assertTrue(content(values).toString().contains("1 good · 0 great · 0 outstanding"));
        replay.kernel().settings().set(HUD, false);
        assertEquals(Element.EMPTY, content(values));
        reel();
        chat(FISH);
        assertEquals(1, values.get(STREAK).orElseThrow());
        chat("Profile ID: 891d6a3b-23ea-4541-80b5-771facc73b17");
        assertEquals(0, values.get(STREAK).orElseThrow());
        assertEquals(0, values.get(TOTAL).orElseThrow());
        assertTrue(values.get(LAST).isEmpty());
    }

    @Test
    void profitIsIndependent() {
        chat(COINS);
        chat(FISH);
        long profit = values.get(FishingTracker.PROFIT).orElseThrow();
        assertEquals(133471, profit);
        replay.kernel().settings().set(Setting.toggle("fishing.treasure.enabled", true), false);
        replay.kernel().features().refresh();
        assertTrue(values.get(SESSION).isEmpty());
        assertTrue(values.get(VALUE).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        now = now.plusSeconds(10);
        chat(COINS);
        chat(FISH);
        assertEquals(2 * profit, values.get(FishingTracker.PROFIT).orElseThrow());
    }

    @Test
    void npcPricesWhereNobodyTrades() {
        replay.prices().bazaar("ENCHANTED_RAW_FISH", 90, 50).lowestBin("DYE_TREASURE", 700);
        chat(FISH);
        assertEquals(200, values.get(VALUE).orElseThrow());
        replay.prices().valuation(Valuation.NPC);
        chat(FISH);
        assertEquals(240, values.get(VALUE).orElseThrow());
        assertTrue(content(values).toString().contains("240") && !content(values).toString().contains("240+"));
        pickup(1);
        assertEquals(240, values.get(VALUE).orElseThrow());
        assertTrue(content(values).toString().contains("240+"));
    }

    private void wear() {
        replay.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.ARMOR_HELMET).set(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(Map.of("id",
                        io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.HELMET), "Hat", List.of(), 1).orElseThrow());
    }

    @Test
    void theArchfiendHelmetDoublesOrDeletesTheDye() {
        var dyes = listen("dye");
        replay.prices().lowestBin("DYE_TREASURE", 700);
        wear();
        chat(FISH);
        chat(DYE);
        chat("Tragically, this item was DELETED by their High Class Archfiend Helmet!");
        replay.ticks(40);
        assertTrue(dyes.isEmpty());
        assertEquals(0L, values.get(DYES).orElseThrow());
        chat(DYE);
        pickup(1);
        chat("Miraculously, this item was DOUBLED by their High Class Archfiend Helmet!");
        pickup(1);
        assertEquals(1, dyes.size());
        assertEquals(1400L, dyes.getFirst().get("value"));
        assertEquals(2L, values.get(DYES).orElseThrow());
    }

    @Test
    void theHelmetWithoutAWordKeepsTheDye() {
        var dyes = listen("dye");
        wear();
        chat(FISH);
        chat(DYE);
        assertTrue(dyes.isEmpty());
        replay.ticks(21);
        assertEquals(1, dyes.size());
        assertEquals(1L, values.get(DYES).orElseThrow());
    }
}
