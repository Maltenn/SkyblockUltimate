package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class EarningsTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private Instant now = Instant.parse("2026-12-15T12:00:00Z");
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", APPLE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private Tracker tracker(String id) { return game.kernel().services().get(Trackers.class).tracker(Id.of(id)); }
    private String earned(String period) { return game.services().modCommands().run("earned " + period).text(); }
    private long value(String key) { return game.session().values().get(ValueKey.of(key, Long.class)).orElseThrow(); }
    private Earnings.Panel card() { return game.session().values().get(Earnings.CARD).orElseThrow(); }

    @Test void addsUpEachPeriodWithoutThePurse() {
        assertEquals("Today: nothing counted", earned(""));
        tracker("slayer").add("profit", 5_000_000);
        tracker("experiments").add("loot", 3_000_000);
        tracker("experiments").add("costs", 1_000_000);
        tracker("coins").add("net", 9_000_000);
        game.ticks(40);
        assertEquals(7_000_000, value("earned.today"));
        assertEquals("Today: 7M coins · Slayer 5M · Experiments 2M · Purse change 9M", earned("today"));

        now = now.plusSeconds(86_400);
        game.warp("mini2", "hub", "Apple", APPLE);
        tracker("fishing_profit").add("coins", -400);
        game.ticks(40);
        assertEquals(-400, value("earned.today"));
        assertEquals(List.of(new Earnings.Row("Fishing", -400)), card().rows());
        assertEquals(6_999_600, value("earned.week"));
        assertEquals(6_999_600, value("earned.total"));
        game.kernel().settings().set(Earnings.PERIOD, "week");
        assertEquals(3, card().rows().size());
        assertFalse(game.services().modCommands().run("earned year").done());
    }

    @Test void fishingCountsAfterBaitLikeItsOwnCard() {
        tracker("fishing_profit").add("coins", 5_000_000);
        tracker("fishing_profit").add("cost", 1_500_000);
        game.ticks(40);
        assertEquals(List.of(new Earnings.Row("Fishing", 3_500_000)), card().rows());
        assertEquals(3_500_000, value("earned.session"));
    }

    @Test void myProfitCountsTheChosenPeriod() {
        game.prices().name("COAL", "Coal").npc("COAL", 2).bazaar("COAL", 8, 6);
        for (String line : List.of("new Mine", "add Mine Coal")) assertTrue(game.services().modCommands().run("profit " + line).done());
        now = now.plusSeconds(4);
        gain(10);
        game.services().modCommands().run("profit reset Mine");
        gain(3);
        assertEquals(3, value("profit.mine.items"));
        game.kernel().settings().set(CustomProfit.PERIOD, "today");
        assertEquals(13, shown());
        assertEquals("Today", game.session().values().get(CustomProfit.CARD).orElseThrow().period().title());
        now = now.plusSeconds(86_400);
        game.ticks(1200);
        assertEquals(0, shown(), "a new day starts without a gain");
        game.kernel().settings().set(CustomProfit.PERIOD, "total");
        assertEquals(13, shown());
        assertEquals(3, value("profit.mine.items"), "the value stays with the session");
    }

    /** Items on the card of My profit, 0 without a card. */
    private long shown() {
        return game.session().values().get(CustomProfit.CARD)
                .map(card -> card.rows().stream().mapToLong(CustomProfit.Row::count).sum()).orElse(0L);
    }

    private void gain(int count) {
        Event event = new ItemGained("COAL", "COAL", "Coal", count);
        game.kernel().events().post(event);
        game.ticks(1);
    }

    @Test void keepsWhatPastDaysEarned() {
        assertEquals("No days kept yet", earned("days"));
        tracker("slayer").add("profit", 5_000_000);
        tracker("garden.income").add("coins", 2_000_000);
        game.ticks(40);
        now = now.plusSeconds(86_400);
        game.warp("mini2", "hub", "Apple", APPLE);
        tracker("diana_loot").add("value", 1_000_000);
        game.ticks(40);
        assertEquals(1_000_000, value("earned.today"));
        assertEquals(7_000_000, value("earned.yesterday"));
        assertEquals(7_000_000, value("earned.day_average"));
        assertEquals(7_000_000, value("earned.best_day"));
        assertEquals(List.of(new Earnings.Row("Yesterday", 7_000_000)), card().past());
        now = now.plusSeconds(3 * 86_400);
        game.warp("mini3", "hub", "Apple", APPLE);
        assertEquals(List.of("Dec 16", "Dec 15"), card().past().stream().map(Earnings.Row::name).toList());
        assertEquals("Earned by day:\nDec 16 · 1M · most from Diana\nDec 15 · 7M · most from Slayer\nAverage 4M", earned("days"));
        assertTrue(game.session().values().get(ValueKey.of("earned.yesterday", Long.class)).isEmpty());
        game.warp("mini4", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        game.ticks(40);
        assertEquals("No days kept yet", earned("days"), "each profile has its own days");
    }

    @Test void damagedDaysAreDropped() {
        var days = EarnedDays.read(null, "2026-12-14 500 Slayer\nrubbish\n2026-13-99 5\n2026-12-13 x");
        assertEquals(1, days.past(java.time.LocalDate.parse("2026-12-15"), 9).size());
        for (int i = 0; i < 70; i++) days.today(java.time.LocalDate.parse("2027-01-01").plusDays(i), 1, "");
        assertEquals(EarnedDays.KEPT, days.save().lines().count());
    }

    @Test void aClockSetBackDoesNotWipeAKeptDay() {
        var days = EarnedDays.read(null, "2026-12-24 5000000 Slayer\n2026-12-25 100 Gifts");
        var eve = java.time.LocalDate.parse("2026-12-24");
        assertFalse(days.today(eve, 0, ""), "after a flight west the day starts at nothing again");
        assertFalse(days.today(eve, 10, "Gifts"));
        assertEquals(5_000_000, days.on(eve).orElseThrow());
        assertTrue(days.today(eve.plusDays(1), 0, ""), "the last day can still go back to nothing");
    }

    @Test void gatheringCounts() {
        tracker("foraging_wood").add("coins", 4_000_000);
        tracker("foraging.tree_gifts").add("coins", 3_000_000);
        tracker("foraging_shards").add("coins", 2_000_000);
        tracker("mining_chest_loot").add("coins", 1_000_000);
        game.ticks(40);
        assertEquals(10_000_000, value("earned.today"));
        assertEquals(List.of("Wood", "Tree Gifts", "Shards", "Treasure chests"),
                card().rows().stream().map(Earnings.Row::name).toList());
    }
}
