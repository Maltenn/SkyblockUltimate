package io.github.maltenn.skyblockultimate.core.track;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrackerStoreTest {
    @TempDir
    Path folder;

    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private final InstantSource clock = () -> now;
    private final List<String> problems = new ArrayList<>();

    private TrackerStore store() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        return new TrackerStore(thread, clock, folder, Runnable::run, problems::add);
    }

    @Test
    void whatBelongsToTheAccountStaysThroughProfilesAndNetworks() {
        UUID me = new UUID(0, 1), other = new UUID(0, 2);
        TrackerStore store = store();
        store.setAccount(me);
        store.setProfile(Optional.of("A"));
        store.account(Id.of("finds")).setLabel("found", "1,2");
        store.tracker(Id.of("finds")).setLabel("found", "profile");
        store.setProfile(Optional.of("B"));
        store.setNetwork(true);
        assertEquals(Optional.of("1,2"), store.account(Id.of("finds")).label("found"));
        for (int tick = 0; tick < TrackerStore.SAVE_DELAY_TICKS; tick++) store.tick();
        assertTrue(Files.exists(folder.resolve("account-" + me + ".json")), "saved without a flush");
        TrackerStore reopened = store();
        assertTrue(reopened.account(Id.of("finds")).label("found").isEmpty());
        reopened.setAccount(other);
        assertTrue(reopened.account(Id.of("finds")).label("found").isEmpty());
        reopened.setAccount(me);
        assertEquals(Optional.of("1,2"), reopened.account(Id.of("finds")).label("found"));
        assertTrue(problems.isEmpty());
    }

    @Test
    void whatIsErasedIsInNoFile() throws Exception {
        TrackerStore store = store();
        store.setProfile(Optional.of("A"));
        Tracker runs = store.tracker(Id.of("runs"));
        runs.setLabel("mates", "Finch");
        store.flush();
        runs.add("n", 1);
        store.flush();
        runs.removeLabel("mates");
        runs.erase();
        try (var files = Files.list(folder)) {
            for (Path file : files.toList()) assertFalse(Files.readString(file).contains("Finch"), file.toString());
        }
        assertEquals(1, runs.total("n"));
        assertTrue(problems.isEmpty());
    }

    @Test
    void aPauseStopsGainsAndTimeButNotState() {
        TrackerStore store = store();
        Tracker coins = store.tracker(Id.of("coins")), other = store.tracker(Id.of("other"));
        List<Boolean> told = new ArrayList<>();
        var listener = store.onPause(() -> told.add(store.paused()));
        assertTrue(coins.count("net", 100));
        other.add("n", 1);
        now = now.plusSeconds(60);
        store.setPaused(true);
        store.setPaused(true);
        now = now.plusSeconds(120);
        assertFalse(coins.count("net", 50));
        coins.add("since_drop", 1);
        other.add("n", 1);
        assertEquals(Duration.ofSeconds(60), coins.activeTime());
        assertEquals(Duration.ofSeconds(60), coins.activeTime(TrackPeriod.TODAY));
        assertEquals(Duration.ofSeconds(180), other.activeTime(), "a tracker that only keeps state goes on");
        store.setPaused(false);
        now = now.plusSeconds(30);
        coins.count("net", 10);
        now = now.plusSeconds(30);
        assertEquals(110, coins.total("net"));
        assertEquals(110, coins.amount(TrackPeriod.TODAY, "net"));
        assertEquals(1, coins.session("since_drop"));
        assertEquals(Duration.ofSeconds(90), coins.activeTime(), "time starts again with the first gain");
        listener.close();
        store.setPaused(true);
        assertEquals(List.of(true, false), told);
    }

    @Test
    void alphaStartsEmptyAndBothNetworksResumeTheirOwnTotals() throws Exception {
        TrackerStore store = store();
        Tracker coins = store.tracker(Id.of("coins"));
        store.setProfile(Optional.of("A"));
        coins.add("net", 100);
        store.setNetwork(true);
        String main = Files.readString(folder.resolve("A.json"));
        assertEquals(0, coins.total("net"));
        coins.add("net", 3);
        store.setProfile(Optional.of("alpha-A"));
        assertTrue(Files.exists(folder.resolve("alpha-unknown.json")));
        assertEquals(0, coins.total("net"));
        coins.add("net", 7);
        store.setProfile(Optional.of("A"));
        assertEquals("alpha-A", store.profile());
        assertEquals(7, coins.session("net"));
        store.setNetwork(false);
        assertEquals("A", store.profile());
        assertEquals(100, coins.total("net"));
        assertEquals(0, coins.session("net"));
        assertEquals(main, Files.readString(folder.resolve("A.json")));
        assertTrue(Files.exists(folder.resolve("alpha-A.json")));
        store.setNetwork(true);
        assertEquals(3, coins.total("net"));
        store.setProfile(Optional.of("alpha-A"));
        assertEquals(7, coins.total("net"));
        assertTrue(problems.isEmpty());
    }

    @Test
    void labelsFollowProfilesWithoutStartingTheClock() {
        TrackerStore store = store();
        Tracker meter = store.tracker(Id.of("rng.slayer"));
        store.setProfile(Optional.of("apple"));
        meter.setLabel("wolf", "Overflux Capacitor");
        now = now.plusSeconds(90);
        assertEquals(Duration.ZERO, meter.activeTime());
        store.setProfile(Optional.of("pear"));
        assertTrue(meter.label("wolf").isEmpty());
        TrackerStore reopened = store();
        reopened.setProfile(Optional.of("apple"));
        assertEquals(Optional.of("Overflux Capacitor"), reopened.tracker(Id.of("rng.slayer")).label("wolf"));
        assertTrue(reopened.tracker(Id.of("rng.dungeon")).label("wolf").isEmpty());
    }

    @Test
    void aResetIsToldToWhoeverShowsTheSession() {
        TrackerStore store = store();
        Tracker coins = store.tracker(Id.of("coins"));
        List<Double> shown = new ArrayList<>();
        var broken = coins.onReset(() -> {
            throw new IllegalStateException("card");
        });
        var first = coins.onReset(() -> shown.add(coins.session("net")));
        coins.add("net", 5);
        store.tracker(Id.of("coins")).resetSession();
        assertEquals(List.of(0.0), shown);
        assertEquals(1, problems.size());
        assertEquals(5, coins.total("net"));
        broken.close();
        first.close();
        coins.resetSession();
        assertEquals(1, shown.size());
        assertEquals(1, problems.size());
    }

    @Test
    void ratesUseActiveTimeOnly() {
        Tracker coins = store().tracker(Id.of("coins"));
        coins.add("net", 1_000);
        now = now.plusSeconds(60);
        coins.add("net", 1_000);
        now = now.plusSeconds(60);
        coins.add("net", 1_000);
        assertEquals(Duration.ofMinutes(2), coins.activeTime());
        assertEquals(90_000, coins.perHour("net"), 0.001);

        now = now.plus(Duration.ofHours(1)); // a break
        coins.add("net", 1_000);
        assertEquals(Duration.ofMinutes(2), coins.activeTime(), "the break does not count");
        assertEquals(4_000, coins.session("net"));
    }

    @Test
    void totalsAreSavedPerProfileAndSessionsStartOverOnSwitch() throws Exception {
        TrackerStore store = store();
        Tracker skills = store.tracker(Id.of("skills"));
        store.setProfile(Optional.of("aaaa-1111"));
        skills.add("Farming", 500);
        for (int i = 0; i < TrackerStore.SAVE_DELAY_TICKS; i++) {
            store.tick();
        }
        assertTrue(Files.exists(folder.resolve("aaaa-1111.json")));

        store.setProfile(Optional.of("bbbb-2222"));
        assertEquals(0, skills.total("Farming"), "the handle follows the profile");
        skills.add("Farming", 10);

        store.setProfile(Optional.of("aaaa-1111"));
        assertEquals(500, skills.total("Farming"));
        assertEquals(0, skills.session("Farming"), "sessions start over");

        TrackerStore reopened = store();
        reopened.setProfile(Optional.of("bbbb-2222"));
        assertEquals(10, reopened.tracker(Id.of("skills")).total("Farming"), "flushed on the switch");
        assertEquals(List.of(), problems);
    }

    @Test
    void unsafeProfileNamesGoToUnknown() {
        TrackerStore store = store();
        store.setProfile(Optional.of("../../evil"));
        assertEquals(TrackerStore.UNKNOWN, store.profile());
    }

    @Test
    void countersThatNeverRestAreSavedEveryMinute() {
        TrackerStore store = store();
        store.setProfile(Optional.of("apple"));
        Tracker crops = store.tracker(Id.of("crops"));
        for (int tick = 0; tick < TrackerStore.LONGEST_UNSAVED_TICKS; tick++) {
            crops.add("wheat", 1);
            store.tick();
        }
        TrackerStore afterCrash = store();
        afterCrash.setProfile(Optional.of("apple"));
        assertEquals(TrackerStore.LONGEST_UNSAVED_TICKS, afterCrash.tracker(Id.of("crops")).total("wheat"));
    }

    @Test
    void aQueuedSaveIsReadBackWhenTheProfileReturns() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        List<Runnable> queue = new ArrayList<>();
        TrackerStore store = new TrackerStore(thread, clock, folder, queue::add, problems::add);
        Tracker crops = store.tracker(Id.of("crops"));
        store.setProfile(Optional.of("apple"));
        crops.add("wheat", 5);
        for (int tick = 0; tick < TrackerStore.SAVE_DELAY_TICKS; tick++) {
            store.tick();
        }
        store.setProfile(Optional.of("pear"));
        store.setProfile(Optional.of("apple"));
        assertEquals(5, crops.total("wheat"));
        crops.add("wheat", 1);
        store.flush();
        queue.forEach(Runnable::run);
        store.setProfile(Optional.of("pear"));
        store.setProfile(Optional.of("apple"));
        assertEquals(6, crops.total("wheat"), "the old save must not come back");
    }

    @Test
    void oneDamagedEntryKeepsTheOthers() throws Exception {
        Files.writeString(folder.resolve("apple.json"),
                "{\"version\":1,\"totals\":{\"a\":5,\"b\":{\"bad\":\"x\",\"n\":2},\"c\":{\"n\":3}}}");
        TrackerStore store = store();
        store.setProfile(Optional.of("apple"));
        assertEquals(2, store.tracker(Id.of("b")).total("n"));
        assertEquals(3, store.tracker(Id.of("c")).total("n"));
    }

    @Test
    void periodsStartOverOnTheirOwnAndSurviveARestart() {
        TrackerStore store = store(); // Monday, midday
        store.setProfile(Optional.of("apple"));
        Tracker coins = store.tracker(Id.of("coins"));
        coins.add("net", 100);
        now = now.plusSeconds(60);
        coins.add("net", 50);
        coins.resetSession();
        assertEquals(0, coins.amount(TrackPeriod.SESSION, "net"));
        assertEquals(150, coins.amount(TrackPeriod.TODAY, "net"), "a session reset keeps the day");
        assertEquals(Duration.ofMinutes(1), coins.activeTime(TrackPeriod.TODAY));
        store.flush();

        now = now.plus(Duration.ofDays(1));
        TrackerStore next = store();
        next.setProfile(Optional.of("apple"));
        Tracker again = next.tracker(Id.of("coins"));
        assertEquals(0, again.amount(TrackPeriod.TODAY, "net"));
        assertEquals(150, again.amount(TrackPeriod.WEEK, "net"));
        assertEquals(150, again.amount(TrackPeriod.MONTH, "net"));
        again.add("net", 1);
        assertEquals(1, again.amount(TrackPeriod.TODAY, "net"));
        now = now.plus(Duration.ofDays(6)); // the Monday after
        assertEquals(0, again.amount(TrackPeriod.WEEK, "net"));
        assertEquals(151, again.amount(TrackPeriod.MONTH, "net"));
        assertEquals(0, again.amount(TrackPeriod.MAYOR, "net"), "a mayor stays for five days and four hours");
        now = now.plus(Duration.ofDays(20));
        assertEquals(0, again.amount(TrackPeriod.MONTH, "net"));
        assertEquals(151, again.amount(TrackPeriod.TOTAL, "net"));
        next.setProfile(Optional.of("pear"));
        assertEquals(0, again.amount(TrackPeriod.TODAY, "net"));
        assertEquals(List.of(), problems);
    }

    @Test
    void theDayEndsAtTheComputersMidnightAlsoOverARestart() {
        ZoneId zone = ZoneId.systemDefault();
        Instant midnight = LocalDate.of(2026, 12, 17).atStartOfDay(zone).toInstant(); // a Thursday
        now = midnight.minusMillis(1);
        TrackerStore store = store();
        store.setProfile(Optional.of("apple"));
        Tracker coins = store.tracker(Id.of("coins"));
        coins.add("net", 100);
        assertEquals(100, coins.amount(TrackPeriod.TODAY, "net"));
        now = midnight;
        assertEquals(0, coins.amount(TrackPeriod.TODAY, "net"));
        store.flush(); // saved before midnight's first gain, read after it
        TrackerStore next = store();
        next.setProfile(Optional.of("apple"));
        Tracker again = next.tracker(Id.of("coins"));
        again.add("net", 5);
        assertEquals(5, again.amount(TrackPeriod.TODAY, "net"));
        assertEquals(105, again.amount(TrackPeriod.WEEK, "net"));
        now = midnight.minusSeconds(5); // the clock is set right, back over midnight
        again.add("net", 1);
        assertEquals(1, again.amount(TrackPeriod.TODAY, "net"));
        assertEquals(106, again.amount(TrackPeriod.WEEK, "net"), "a small step back keeps the week");
        assertEquals(106, again.total("net"));
    }

    @Test
    void aMayorsTermEndsWithTheElection() {
        var term = Election.Term.at(now);
        now = term.end().minusMillis(1);
        TrackerStore store = store();
        store.setProfile(Optional.of("apple"));
        Tracker coins = store.tracker(Id.of("coins"));
        coins.add("net", 100);
        assertEquals(100, coins.amount(TrackPeriod.MAYOR, "net"));
        now = term.end();
        assertEquals(0, coins.amount(TrackPeriod.MAYOR, "net"));
        coins.add("net", 7);
        store.flush();
        now = Election.Term.at(now).end().minusMillis(1);
        TrackerStore next = store();
        next.setProfile(Optional.of("apple"));
        assertEquals(7, next.tracker(Id.of("coins")).amount(TrackPeriod.MAYOR, "net"), "one term, one name");
    }

    @Test
    void aFileFromBeforePeriodsKeepsItsTotalsAndYearsOfPlayStaySmall() throws Exception {
        Files.writeString(folder.resolve("apple.json"), "{\"version\":1,\"totals\":{\"coins\":{\"net\":40}}}");
        TrackerStore store = store();
        store.setProfile(Optional.of("apple"));
        Tracker coins = store.tracker(Id.of("coins"));
        assertEquals(40, coins.total("net"));
        assertEquals(0, coins.amount(TrackPeriod.TODAY, "net"));
        coins.add("net", 1);
        assertEquals(41, coins.total("net"));
        assertEquals(1, coins.amount(TrackPeriod.TODAY, "net"));
        store.flush();
        long first = Files.size(folder.resolve("apple.json"));
        for (int day = 0; day < 800; day++) {
            now = now.plus(Duration.ofDays(1));
            coins.add("net", 1);
        }
        store.flush();
        long later = Files.size(folder.resolve("apple.json"));
        assertTrue(later < first + 100, first + " bytes grew to " + later);
        assertEquals(List.of(), problems);
    }

    @Test
    void replacedCountersAndDamagedPeriodsDoNotLeak() throws Exception {
        Files.writeString(folder.resolve("apple.json"), """
                {"version":1,"totals":{"a":{"n":3}},"periods":{
                "today":{"from":"2026-12-14","amounts":{"a":{"n":2,"bad":[]},"b":7},"active":[]},
                "week":5,"month":{"amounts":{}},"mayor":{"from":{}}}}""");
        TrackerStore store = store();
        store.setProfile(Optional.of("apple"));
        Tracker a = store.tracker(Id.of("a"));
        assertEquals(3, a.total("n"));
        assertEquals(2, a.amount(TrackPeriod.TODAY, "n"));
        assertEquals(0, a.amount(TrackPeriod.TODAY, "bad"));
        assertEquals(0, a.amount(TrackPeriod.WEEK, "n"));
        a.replace("n", 9);
        assertEquals(0, a.amount(TrackPeriod.TODAY, "n"));
        assertEquals(List.of(), problems);
    }

    @Test
    void aClockSetBackNeitherShortensNorAddsActiveTime() {
        Tracker crops = store().tracker(Id.of("crops"));
        crops.add("wheat", 1);
        now = now.plusSeconds(30);
        crops.add("wheat", 1);
        Duration before = crops.activeTime();
        now = now.minus(Duration.ofHours(1));
        crops.add("wheat", 1);
        assertEquals(before, crops.activeTime());
        now = now.plusSeconds(10);
        crops.add("wheat", 1);
        assertEquals(before.plusSeconds(10), crops.activeTime());
        crops.add("wheat", Double.NaN);
        crops.replace("wheat", Double.POSITIVE_INFINITY);
        assertEquals(4, crops.total("wheat"));
    }

    @Test
    void entriesOfAnotherShapeAreSkippedAndCanBeWrittenAgain() throws Exception {
        Files.writeString(folder.resolve("apple.json"), "{\"totals\":{\"a\":{\"n\":2,\"inf\":1e999,\"o\":{},\"z\":null}},"
                + "\"labels\":{\"a\":5,\"b\":{\"x\":[],\"y\":7}}}");
        TrackerStore store = store();
        store.setProfile(Optional.of("apple"));
        Tracker a = store.tracker(Id.of("a"));
        assertEquals(2, a.total("n"));
        assertEquals(0, a.total("inf"));
        assertTrue(a.label("x").isEmpty());
        assertTrue(store.tracker(Id.of("b")).label("x").isEmpty());
        assertEquals("7", store.tracker(Id.of("b")).label("y").orElseThrow());
        a.setLabel("x", "fine");
        store.flush();
        TrackerStore again = store();
        again.setProfile(Optional.of("apple"));
        assertEquals("fine", again.tracker(Id.of("a")).label("x").orElseThrow());
        assertEquals(List.of(), problems);
        Files.writeString(folder.resolve("pear.json"), "{\"totals\":[]}");
        again.setProfile(Optional.of("pear"));
        assertEquals(1, problems.size(), "counters that are gone are not gone quietly");
    }

    @Test
    void aProfileNameThatIsNoFileNameStaysInsideTheFolder() {
        TrackerStore store = store();
        for (String name : List.of("../x", "", "a/b", "x".repeat(65))) {
            store.setProfile(Optional.of("apple"));
            store.setProfile(Optional.of(name));
            assertEquals("unknown", store.profile(), name);
        }
    }

    /** Months of totals may still be saved by hand, so three saves later the damaged file is there. */
    @Test
    void aDamagedTrackerFileStaysOnDisk() throws Exception {
        String damaged = "{\"version\":1,\"totals\":{\"coins\":{\"net\":5000000}";
        Files.writeString(folder.resolve("apple.json"), damaged);
        TrackerStore store = store();
        Tracker coins = store.tracker(Id.of("coins"));
        store.setProfile(Optional.of("apple"));
        for (int i = 0; i < 3; i++) {
            coins.add("net", 1);
            store.flush();
        }
        assertEquals(damaged, Files.readString(folder.resolve("apple.json.broken")));
    }

    @Test
    void aMistypedNameResetsNothingAndSaysSo() {
        TrackerStore store = store();
        store.tracker(Id.of("coins")).add("gained", 5);
        assertFalse(store.resetSession(Id.of("coin")));
        assertFalse(store.resetSession(Id.of("coin")), "asking does not make it exist");
        assertTrue(store.resetSession(Id.of("coins")));
        assertEquals(0, store.tracker(Id.of("coins")).session("gained"));
    }
}
