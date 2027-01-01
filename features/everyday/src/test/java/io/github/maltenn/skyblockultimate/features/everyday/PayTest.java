package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage.Row;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage.State;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** Coins an hour, hand-played: what the counters credit and when, against the hours a player with a watch would write down. */
class PayTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private Instant now = Instant.parse("2026-12-15T12:00:00Z");
    private ReplayHarness game;
    private RankedPage page;
    private float yaw;
    private int server;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(1, 70, 1)); }
            @Override public Optional<Look> look() { return Optional.of(new Look(yaw, 0)); }
        });
        warp("hub");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String mode) {
        game.warp("mini" + ++server, mode, "Apple", APPLE);
        pass(2, false);
    }

    private Tracker tracker(String id) { return game.services().trackers().tracker(Id.of(id)); }

    private String run(String command) { return game.services().modCommands().run(command).text(); }

    /** Lets time go by, with the player moving or not. */
    private void pass(int seconds, boolean awake) {
        for (int i = 0; i < seconds; i += 2) {
            now = now.plusSeconds(2);
            if (awake) yaw++;
            game.ticks(40);
        }
    }

    private List<Row> open(TrackPeriod period) {
        page = null;
        assertEquals("", run("earned"));
        page.version();
        return page.rows(period.ordinal());
    }

    private Row row(String id) {
        return open(TrackPeriod.TODAY).stream().filter(row -> row.id().equals(id)).findFirst().orElseThrow();
    }

    private static String text(List<Element> elements) { return elements.toString(); }

    private void bosses(int count, int seconds, long profit) {
        for (int i = 0; i < count; i++) {
            pass(seconds, true);
            tracker("slayer").count("kills", 1);
            tracker("slayer").count("profit", profit);
            pass(2, true);
        }
    }

    @Test void aSlowBossStillTakesItsTime() {
        // Four minutes each, half a million: 7.4M an hour. The tracker's own clock saw nothing but the kills.
        bosses(10, 240, 500_000);
        assertTrue(tracker("slayer").activeTime(TrackPeriod.TODAY).toMinutes() < 1);
        var row = row("slayer");
        assertEquals("7.4M/h", row.gain());
        assertEquals("5M", row.price());
        assertEquals("40m", row.note());
    }

    @Test void timeAwayFromTheKeyboardIsNoTime() {
        bosses(10, 178, 500_000);
        String before = row("slayer").note();
        pass(1200, false);
        bosses(1, 178, 500_000);
        assertEquals("30m", before);
        assertTrue(Set.of("34m", "35m").contains(row("slayer").note()), row("slayer").note());
    }

    @Test void aRunCountsFromTheDoorAndItsChestLater() {
        for (int i = 0; i < 4; i++) {
            warp("dungeon");
            pass(600, true);
            warp("dungeon_hub");
            pass(60, true);
            tracker("dungeon_chests").count("profit", 1_000_000);
            pass(2, true);
        }
        var row = row("dungeons");
        // 4M in 40 minutes of runs and 4 to 5 between them.
        assertEquals("44m", row.note());
        assertEquals("5.4M/h", row.gain());
    }

    @Test void oresAndSharedLootFollowTheArea() {
        warp("mining_3");
        var area = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class)
                .publish(SkyblockValues.AREA);
        for (String place : List.of("Royal Mines", "Dwarven Base Camp", "Glacite Tunnels", "Great Glacite Lake")) {
            area.set(place);
            pass(58, true);
            tracker("mining_ore").count("coins", 1000);
            tracker("mining_gem").count("coins", 200);
            tracker("mining_chest_loot").count("coins", 300);
            if (place.equals("Royal Mines")) tracker("mining_monolith").count("coins", 500);
            pass(2, true);
        }
        assertEquals("2k", row("dwarven").price());
        assertTrue(row("dwarven").note().startsWith("1m "));
        assertEquals("4.5k", row("tunnels").price());
        assertEquals("3m", row("tunnels").note());
        area.set("Royal Mines");
        pass(58, true);
        tracker("mining_ore").count("coins", 1000);
        pass(2, true);
        assertTrue(row("dwarven").note().startsWith("2m "));
        warp("mineshaft");
        tracker("mining_ore").count("coins", 500);
        pass(60, true);
        assertEquals("5k", row("tunnels").price());
        assertEquals("4m", row("tunnels").note());
        warp("crystal_hollows");
        tracker("mining_ore").count("coins", 5000);
        pass(60, true);
        tracker("fishing_profit").count("casts", 1);
        pass(120, true);
        assertEquals("5k", row("hollows").price());
        assertEquals("1m", row("hollows").note());
    }

    @Test void daysKeepTheirOriginalActivityAndSkipUnknownRows() {
        String old = "2026-12-15 450 tunnels 500 60 100";
        String newer = "2026-12-15 450 dwarven 900 120 50";
        assertEquals(old, PayDays.read(old).save());
        assertEquals(newer + "\n" + old, PayDays.read(old + "\n" + newer + "\n"
                + newer.replace("dwarven", "future")).save());
    }

    @Test void miningIsWhereItIsMined() {
        warp("crystal_hollows");
        for (int i = 0; i < 20; i++) {
            pass(100, true);
            tracker("mining_gem").count("coins", 200_000);
        }
        // Collecting crystals: no gem, no chest for a quarter of an hour, and then a bundle.
        pass(900, true);
        tracker("mining_nucleus_profit").add("runs", 1);
        tracker("mining_nucleus_profit").add("coins", 1_000_000);
        pass(2, true);
        assertEquals("48m", row("hollows").note());
        warp("mineshaft");
        pass(120, true);
        tracker("mining_corpse").add("coins", 905_000);
        tracker("mining_corpse").add("powder_coins", 5000);
        pass(2, true);
        assertEquals("900k", row("tunnels").price());
        assertEquals("Too short to compare", row("tunnels").group());
        assertEquals(State.UNKNOWN, row("tunnels").state());
        assertEquals("", row("tunnels").gain());
    }

    @Test void farmingIsOneActivityAndItsHourCountsOnce() {
        for (int i = 0; i < 60; i++) {
            pass(40, true);
            tracker("garden.income").count("coins", 100_000);
            if (i % 5 == 0) tracker("garden_pest_profit").count("profit", 50_000);
        }
        pass(2, true);
        assertEquals("40m", row("farming").note());
        assertEquals("6.6M", row("farming").price());
    }

    @Test void oneLuckyFindDoesNotWinTheRanking() {
        bosses(20, 118, 500_000);
        for (int i = 0; i < 20; i++) {
            pass(118, true);
            tracker("fishing_profit").count("casts", 1);
            tracker("fishing_profit").count("coins", i == 9 ? 100_000_000 : 300_000);
            pass(2, true);
        }
        var rows = open(TrackPeriod.TODAY);
        assertEquals(List.of("slayer", "fishing"), rows.stream().map(Row::id).toList());
        assertTrue(rows.get(1).note().endsWith("95% in one find"), rows.get(1).note());
        assertTrue(text(page.details("fishing")).contains("With all of it"));
        assertTrue(run("earned today").endsWith("Pays best: " + "Slayer, " + rows.get(0).gain() + " · Fishing, " + rows.get(1).gain()));
    }

    @Test void whatCannotBeRankedStandsApart() {
        tracker("items.bazaar_flip").add("profit", 5_000_000);
        tracker("experiments").add("loot", 3_000_000);
        tracker("experiments").add("costs", 1_000_000);
        game.ticks(40);
        var rows = open(TrackPeriod.TODAY);
        assertEquals(List.of("Bazaar flips", "Experiments"), rows.stream().map(Row::name).toList());
        assertEquals(List.of("5M", "2M"), rows.stream().map(Row::price).toList());
        assertTrue(rows.stream().allMatch(row -> row.group().equals("Without an hourly rate") && row.gain().isEmpty()));
        assertEquals("7M coins", page.facts());
    }

    @Test void pausedTrackersTimeNothing() {
        bosses(3, 118, 500_000);
        game.services().trackers().setPaused(true);
        pass(300, true);
        // A counter that does not know of the pause.
        tracker("dragon_profit").add("profit", 9_000_000);
        pass(2, true);
        game.services().trackers().setPaused(false);
        pass(4, true);
        assertEquals("6m", row("slayer").note());
        assertTrue(open(TrackPeriod.TODAY).stream().noneMatch(row -> row.id().equals("dragons")));
    }

    @Test void aSavedDayComesBackAndDamageIsDropped() {
        var days = PayDays.read("2026-12-14 535 slayer 6000000 3600 1000000\nrubbish\n2026-12-14 535 slayer x 1 1\n"
                + "2026-12-14 535 nothing 1 1 1\n2026-13-14 535 slayer 1 1 1\n2026-12-13 535 slayer 1 -5 1");
        assertEquals("2026-12-14 535 slayer 6000000 3600 1000000", days.save());
        var later = LocalDate.parse("2027-01-01");
        for (int i = 0; i < 90; i++) days.add(new PayDays.Day(later.plusDays(i), 536), PayActivity.GHOSTS, 1, 1);
        assertEquals(PayDays.KEPT, days.save().lines().count());
    }

    @Test void theMiddleDayAndTheMayor() {
        var days = PayDays.read(String.join("\n", "2026-12-12 535 slayer 4000000 3600 100", "2026-12-13 535 slayer 90000000 3600 100",
                "2026-12-14 535 slayer 6000000 3600 100", "2026-12-14 536 slayer 100 60 100"));
        var all = days.rates(day -> true).get(PayActivity.SLAYER);
        assertEquals(6_000_000, all.middleDay());
        assertEquals(3, all.days());
        assertEquals(60, days.rates(day -> day.term() == 536).get(PayActivity.SLAYER).seconds());
    }

    @Test void theGoalCountsWhatIsThere() {
        assertTrue(run("earned goal").startsWith("No goal yet"));
        game.prices().name("HYPERION", "Hyperion").lowestBin("HYPERION", 1_000_000_000);
        bosses(20, 118, 500_000);
        game.session().values().publish(SkyblockValues.PURSE).set(100_000_000L);
        assertEquals("Hyperion: 900M left · Slayer ~60h. Your purse alone: the tab list does not show your bank", run("earned goal Hyperion"));
        game.session().values().publish(SkyblockValues.BANK).set("300M");
        game.session().values().publish(SkyblockValues.PERSONAL_BANK).set("100M");
        assertEquals("Hyperion: 500M left · Slayer ~33h. With 300M in the co-op bank", run("earned goal"));
        game.prices().lowestBin("HYPERION", 400_000_000);
        assertTrue(run("earned goal").startsWith("Hyperion: you have the coins"), "the price updates by itself");
        assertTrue(run("earned goal 1.5b").startsWith("1.5B coins: 1B left"));
        row("slayer");
        assertTrue(text(page.summary()).contains("1.5B coins"));
        page.actions("slayer").getFirst().local().orElseThrow().run();
        assertEquals("There is no goal", run("earned goal off"));
        assertTrue(run("earned goal 0").contains("Give an amount"));
        assertTrue(run("earned goal Hiperion").contains("Did you mean Hyperion?"));
    }

    /** Whether somebody asks for a coin or for a hundred billion, a Hyperion costs what it did all week. */
    @Test void oneAbsurdListingMovesNoGoal() {
        game.prices().name("HYPERION", "Hyperion").averageBin("HYPERION", 1_100_000_000, 1_000_000_000);
        game.session().values().publish(SkyblockValues.PURSE).set(100_000_000L);
        for (double listing : new double[] {1_000_000_000, 1, 1e11}) {
            game.prices().lowestBin("HYPERION", listing);
            assertTrue(run("earned goal Hyperion").startsWith("Hyperion: 900M left"), run("earned goal"));
        }
        game.prices().averageBin("HYPERION", 1_100_000_000, 0);
        assertTrue(run("earned goal").startsWith("Hyperion: 1B left"), "one day, while three are missing");
    }

    @Test void ironmanSavesForAnAmount() {
        game.prices().name("HYPERION", "Hyperion").lowestBin("HYPERION", 1_000_000_000);
        run("earned goal Hyperion");
        game.prices().valuation(Valuation.NPC);
        assertEquals("Hyperion: no price", run("earned goal"));
        assertTrue(run("earned goal Hyperion").contains("cannot be bought"));
        bosses(16, 118, 500_000);
        row("slayer");
        assertTrue(page.facts().endsWith("at NPC prices"));
    }

    @Test void aResetSessionStartsAgain() {
        bosses(20, 118, 500_000);
        assertEquals(1, open(TrackPeriod.SESSION).size());
        tracker("slayer").resetSession();
        assertEquals(0, open(TrackPeriod.SESSION).size());
        assertEquals("Nothing timed yet. Play, and come back", page.nothing(0));
        assertEquals(1, open(TrackPeriod.WEEK).size());
    }

    @Test void everyCounterIsTimedOrSaysWhyNot() {
        for (var source : Earnings.SOURCES) {
            var activities = PayActivity.with(source.tracker());
            assertNotEquals(activities.isEmpty(), !Earnings.ASIDE.containsKey(source.name()), source.name());
            var feeds = new ArrayList<>(PayActivity.MINING);
            for (var activity : activities) feeds.addAll(activity.feeds);
            if (!activities.isEmpty()) assertTrue(feeds.stream().anyMatch(feed -> feed.tracker().equals(source.tracker())
                    && feed.coins().equals(source.counter()) && Objects.equals(feed.costs(), source.costs())), source.name());
        }
    }

    @Test void timesAreKeptAcrossARestartOfTheFeature() {
        bosses(20, 118, 500_000);
        pass(62, false);
        String saved = tracker("everyday.earnings").label("paid").orElseThrow();
        assertTrue(saved.contains(" slayer "), saved);
        game.warp("mini90", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        pass(4, false);
        assertEquals(List.of(), open(TrackPeriod.WEEK), "another profile has its own hours");
        warp("hub");
        assertEquals("40m", row("slayer").note());
    }
}
