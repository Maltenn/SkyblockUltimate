package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.features.dungeons.RunLogBook.Run;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RunLogTest {
    private static final String LOST = "Team Score: 180 (B)", WON = "Team Score: 305 (S+)", END = " ☠ Defeated Necron in 6m 0s";
    private ReplayHarness game;
    private long now = 1_800_000_000_000L;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var features = module.features().stream().filter(f -> Set.of("dungeons.run_log", "dungeons.stats", "dungeons.secrets")
                .contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), features));
        connect("mini1");
        profile(1);
    }

    private void connect(String server) {
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location(server, "SKYBLOCK", null, "dungeon", null));
    }

    private void profile(int n) {
        chat("You are playing on profile: " + (n == 1 ? "Banana" : "Apple"));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + n);
    }

    private void side(String floor, String time) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (" + floor + ")"),
                GameText.of("12/14/26 m1"), GameText.of("Time Elapsed: " + time), GameText.of("Cleared: 100% (280)"))));
        game.ticks(10);
    }

    private void chat(String line) {
        game.accept(DungeonsTest.chat(line));
        assertEquals(List.of(), game.errors());
    }

    private String totals(String command) { return game.services().modCommands().run(command).text(); }

    /** The runs a command prints, newest last, without the mod's mark. */
    private List<String> lines(String command) {
        int before = game.alerts().size();
        totals(command);
        return game.alerts().subList(before, game.alerts().size()).stream().map(s -> s.replace("chat [SBU] ", "")).toList();
    }

    private void run(String floor, String score) {
        side(floor, "05s");
        now += 355_000;
        side(floor, "06m 00s");
        chat(score);
    }

    @Test void oneLineForARun() {
        assertEquals("No dungeon runs yet.", totals("runs"));
        var cls = game.kernel().services().get(Values.class).publish(Teammates.MY_CLASS);
        side("F7", "05s");
        cls.set("mage");
        chat(" ☠ You were killed by Zombie Grunt and became a ghost.");
        chat(" ☠ Player1 was killed by Crypt Lurker and became a ghost.");
        now += 355_000;
        side("F7", "06m 00s");
        chat(WON);
        chat(END);
        chat("                         Secrets Found: 14");
        game.ticks(200);
        now += 7_200_000;
        assertEquals(List.of("F7 6:00 · 305 S+ · Mage · 14 secrets · 1 death · 2h ago"), lines("runs"));
        assertEquals("F7: 1 run · 1 S+ · best 6:00 · typical 6:00", totals("runs f7"));
        assertEquals("No M7 runs yet.", totals("runs m7"));
        assertTrue(totals("runs f9").contains("Type a floor"));
    }

    @Test void lateDefeatLineMakesItAWin() {
        run("F7", LOST);
        assertEquals("1 run · 1 lost", totals("runs"));
        now += 3_000;
        chat(END);
        assertEquals("1 run", totals("runs"));
        assertEquals("F7: 1 run · best 6:00 · typical 6:00", totals("runs 7"));
        // The next run's boss says nothing about a run lost before it.
        run("F7", LOST);
        now += 90_000;
        chat(END);
        assertEquals("2 runs · 1 lost · 10.0 runs/h", totals("runs"));
    }

    @Test void aRejoinKeepsTheRunAndItsDeaths() {
        side("F7", "05s");
        chat(" ☠ You were killed by Zombie Grunt and became a ghost.");
        now += 100_000;
        side("F7", "01m 45s");
        connect("mini1");
        profile(1);
        side("F7", "01m 50s");
        chat(" ☠ You were killed by Zombie Grunt and became a ghost.");
        now += 255_000;
        side("F7", "06m 00s");
        chat(LOST);
        connect("mini1");
        now += 2_000;
        side("F7", "06m 02s");
        chat(END);
        profile(1);
        assertEquals(List.of("F7 6:00 · 180 B · 2 deaths · just now"), lines("runs"));
    }

    @Test void joiningLateClaimsNoDeaths() {
        side("F7", "03m 00s");
        chat(" ☠ You were killed by Zombie Grunt and became a ghost.");
        now += 180_000;
        side("F7", "06m 00s");
        chat(WON);
        assertEquals(List.of("F7 6:00 · 305 S+ · just now"), lines("runs"));
    }

    @Test void profilesStayApartAndSwitchingOffKeepsTheList() {
        run("F7", WON);
        profile(2);
        assertEquals("No dungeon runs yet.", totals("runs"));
        run("M3", WON);
        profile(1);
        assertEquals("1 run · 1 S+", totals("runs"));
        assertEquals("No M3 runs yet.", totals("runs m3"));
        var settings = game.kernel().services().get(Settings.class);
        var on = Setting.toggle("dungeons.run_log.enabled", true);
        settings.set(on, false);
        game.ticks(2);
        settings.set(on, true);
        game.ticks(2);
        assertEquals("1 run · 1 S+", totals("runs"));
    }

    @Test void runsBeforeTheProfileIsKnownWait() {
        run("F7", WON);
        connect("mini2");
        run("F6", WON);
        profile(1);
        assertEquals(2, lines("runs").size());
        assertTrue(lines("runs").getLast().startsWith("F6"));
    }

    @Test void aDamagedLineCostsOneRun() {
        run("F7", WON);
        run("F6", WON);
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("dungeons.run_log"));
        var saved = new ArrayList<>(tracker.label("runs").orElseThrow().lines().toList());
        assertEquals(3, saved.size());
        for (String damage : List.of("", "x", "1 F9 1 1 S 1 1 1 1 -", "1 F7 1 1 S 1 1 1 1 Q", "1 F7 -5 1 S 1 1 1 1 -", "1 F7 1 99999 S 1 1 1 1 -")) {
            saved.set(1, damage);
            assertEquals(List.of("F7"), RunLogBook.read(String.join("\n", saved)).floors(), damage);
        }
        assertTrue(RunLogBook.read("").empty());
        assertTrue(RunLogBook.read("9\n" + saved.getLast()).empty());
    }

    private void team(String... rows) {
        game.services().setParty(new io.github.maltenn.skyblockultimate.api.skyblock.Party() {
            @Override public Optional<String> localName() { return Optional.of("Me"); }
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { return false; }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<io.github.maltenn.skyblockultimate.api.world.Vec3> position(String uuid) { return Optional.empty(); }
        });
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Arrays.stream(rows).map(GameText::of).toList()));
    }

    private String joined(String name) {
        String line = "Party Finder > [MVP+] " + name + " joined the dungeon group! (Archer Level 9)";
        var decision = game.services().chatFilter().decide(line);
        return decision.inserts().stream().flatMap(i -> i.spans().stream()).map(s -> s.text()).reduce("", String::concat);
    }

    @Test void itKnowsWhoWasThere() {
        team("[200] Me (Mage XL)", "[88] Alex (Archer XX)", "[312] [MVP+] Sam_1 (DEAD)", "[9] Nobody (EMPTY)");
        run("F7", LOST);
        run("F7", WON);
        now += 90_000;
        team("[200] Me (Mage XL)", "[88] Alex (Tank XX)");
        run("M3", LOST);
        lines("runs");
        assertTrue(game.hovers().contains("With Alex, Sam_1"), game.hovers().toString());
        assertEquals(" · 3 runs · last M3 B, lost", joined("alex"));
        assertEquals(" · 2 runs · last F7 S+", joined("Sam_1"));
        assertEquals("", joined("Me"));
        var notes = game.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.PlayerNotes.KEY);
        notes.set(new io.github.maltenn.skyblockultimate.api.skyblock.PlayerNotes(Map.of("alex", "a really long remark about somebody")));
        assertEquals(" · a really long remark about s… · 3 runs · last M3 B, lost", joined("Alex"));
        notes.close();
        assertEquals("", joined("Stranger"));
        var streaming = game.session().values().publish(io.github.maltenn.skyblockultimate.api.text.DisplayMasks.STREAMER);
        streaming.set(true);
        assertEquals("", joined("Alex"));
        int hovers = game.hovers().size();
        lines("runs");
        assertEquals(hovers, game.hovers().size());
        streaming.close();
        connect("mini2");
        profile(1);
        assertEquals(" · 2 runs · last F7 S+", joined("Sam_1"));
        profile(2);
        assertEquals("", joined("Alex"));
        profile(1);
        assertTrue(totals("runs forget").contains("forgotten"));
        assertEquals("", joined("Alex"));
        assertEquals(3, lines("runs").size());
    }

    @Test void forgettingWaitsForTheProfile() {
        team("[200] Me (Mage XL)", "[88] Alex (Archer XX)");
        run("F7", WON);
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged(Optional.of("Banana"), "Apple"));
        assertEquals("Your profile is not known yet. Try again in a moment.", totals("runs forget"), "no promise about names it has not read");
    }

    @Test void namesAreKeptOnlyWhenWanted() {
        game.kernel().services().get(Settings.class).set(RunLog.TOGETHER, false);
        team("[200] Me (Mage XL)", "[88] Alex (Archer XX)");
        run("F7", WON);
        game.kernel().services().get(Settings.class).set(RunLog.TOGETHER, true);
        assertEquals("", joined("Alex"));
    }

    @Test void linesFromBeforeAndDamagedNames() {
        String old = "1\n5 F7 300 300 S+ 1 -1 0 -1 M";
        assertEquals(List.of(), RunLogBook.read(old).newest().mates());
        assertEquals(List.of("Alex", "Sam_1"), RunLogBook.read(old + " Alex,Sam_1").newest().mates());
        assertEquals(old + " Alex,Sam_1", RunLogBook.read(old + " Alex,Sam_1").encode());
        for (String damage : List.of(" ", " a,", " a,b,c,d,e", " no-name", " Alex Sam")) assertTrue(RunLogBook.read(old + damage).empty(), damage);
    }

    private static Run at(long minute, String floor) {
        return new Run(minute * 60_000, floor, 300, 300, "S+", true, -1, false, -1, "M");
    }

    @Test void theRateCountsRunsWithoutALongPause() {
        // Ends at 100, 90 and 80, five minutes each: three runs in 25 minutes. The one before was hours ago.
        var runs = List.of(at(400, "F7"), at(390, "F7"), at(380, "F7"), at(100, "F7"));
        assertEquals(7.2, RunLogBook.perHour(runs).orElseThrow(), .001);
        assertTrue(RunLogBook.perHour(List.of(at(400, "F7"), at(100, "F7"))).isEmpty());
        assertTrue(RunLogBook.perHour(List.of()).isEmpty());
        assertTrue(RunLog.line(at(400, "F7"), 400 * 60_000 + 49 * 3_600_000L).endsWith(" · Mage · 2d ago"));
    }

    @Test void onlyTheNewestAreKept() {
        var book = new RunLogBook();
        Stream.iterate(1, i -> i + 1).limit(130).forEach(i -> book.add(at(i * 10, i % 2 == 0 ? "F7" : "M4")));
        assertEquals(RunLogBook.KEPT, book.of("").size());
        assertEquals(130 * 10 * 60_000, book.newest().end());
        assertEquals(book.of(""), RunLogBook.read(book.encode()).of(""));
        assertTrue(RunLog.totals("", book.of("")).startsWith("last 100 runs"));
    }
}
