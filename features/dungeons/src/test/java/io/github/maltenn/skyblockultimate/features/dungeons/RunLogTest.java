package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.page.RankedListPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.features.dungeons.RunLogBook.Run;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RunLogTest {
    private static final String LOST = "Team Score: 180 (B)", WON = "Team Score: 305 (S+)", END = " ☠ Defeated Necron in 6m 0s";
    @TempDir Path folder;
    private ReplayHarness game;
    private long now = 1_800_000_000_000L;

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().getFirst();
        var features = module.features().stream().filter(f -> Set.of("dungeons.run_log", "dungeons.stats", "dungeons.secrets", "dungeons.kuudra_records")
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

    private RankedPage page;

    private void window() {
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
    }

    private String detail(String id) {
        var elements = page.details(id);
        assertFalse(elements.toString().contains("Alex"));
        var layout = new ElementLayout(new FixedWidthMeasurer()).forNarrowPanels();
        for (var line : elements) {
            var node = layout.layout(line, Constraints.loose(120, Float.POSITIVE_INFINITY));
            assertTrue(node.width() <= 120 && node.height() > 0);
        }
        return elements.stream().map(Element.Text.class::cast).flatMap(t -> t.spans().stream())
                .map(Span::text).collect(java.util.stream.Collectors.joining(" "));
    }

    @Test void pageFollowsRunsAndProfiles() {
        window();
        assertEquals("No dungeon runs yet.", totals("runs"));
        assertEquals("No Kuudra runs yet.", totals("kuudra"));
        assertNull(page);
        team("[200] Me (Mage XL)", "[88] Alex (Archer XX)");
        run("F7", WON);
        assertEquals("No M7 runs yet.", totals("runs m7"));
        assertNull(page);
        assertEquals("", totals("runs 7"));
        assertEquals(List.of("Dungeon", "Kuudra", "By floor"), page.tabs());
        assertEquals("F7", page.options().getFirst().label());
        var id = page.rows(0).getFirst().id();
        assertTrue(detail(id).contains("Alex"));
        assertFalse(page.rows(0).toString().contains("Alex"));
        long version = page.version();
        now += 1000;
        assertEquals(version, page.version());
        now += 60_000;
        assertNotEquals(version, page.version());
        page.options().getFirst().local().orElseThrow().run();
        var list = new RankedListPage(page, ignored -> fail());
        var root = new UiRoot(list, new UiContext(new FixedWidthMeasurer(), Themes.blocky(Themes.MODERN),
                new AnimationClock(), new Clipboard.Memory()));
        for (int width : List.of(480, 426)) {
            int height = width == 480 ? 270 : 240;
            root.resize(new Rect(0, 0, width, height));
            root.layout();
            assertTrue(list.sheetBounds().bottom() <= height);
            assertTrue(list.optionButtons().getFirst().bounds().right() <= width);
            assertTrue(list.optionButtons().getFirst().bounds().width() > 0);
        }
        run("M3", LOST);
        list.refresh();
        assertEquals(2, list.shown().size());
        assertEquals(id, list.picked());
        assertEquals("M3 lost", page.rows(0).getFirst().name());
        assertEquals(2, page.rows(2).size());
        assertTrue(page.summary(0).toString().contains("1 lost"));
        var settings = game.kernel().services().get(Settings.class);
        settings.set(RunLog.TOGETHER, false);
        assertFalse(detail(id).contains("Alex"));
        settings.set(RunLog.TOGETHER, true);
        assertTrue(detail(id).contains("Alex"));
        game.warp("mini3", "hub", "Banana", "691d6a3b-23ea-4541-80b5-771facc73b11");
        list.refresh();
        assertEquals(id, list.picked());
        assertTrue(detail(id).contains("Alex"));
        profile(2);
        list.refresh();
        assertTrue(list.shown().isEmpty());
        assertTrue(detail(id).isEmpty());
        profile(1);
        assertEquals(2, page.rows(0).size());
    }

    @Test void privateKuudraDetailsAndSwitches() {
        hollow(true, "Alex");
        down();
        window();
        assertEquals("No T4 runs yet.", totals("kuudra 4"));
        assertNull(page);
        assertEquals("", totals("kuudra t5"));
        assertEquals(1, page.startTab());
        assertEquals("T5", page.options().getFirst().label());
        var row = page.rows(1).getFirst();
        assertEquals("", row.gain());
        assertTrue(detail(row.id()).contains("Alex"));
        assertFalse(detail(row.id()).contains("Lag"));
        var stream = game.session().values().publish(io.github.maltenn.skyblockultimate.api.text.DisplayMasks.STREAMER);
        long version = page.version();
        stream.set(true);
        assertNotEquals(version, page.version());
        assertFalse(detail(row.id()).contains("Alex"));
        stream.close();
        assertTrue(detail(row.id()).contains("Alex"));
        var original = page;
        assertTrue(totals("runs forget").contains("forgotten"));
        assertSame(original, page);
        assertFalse(detail(row.id()).contains("Alex"));
        page.options().getFirst().local().orElseThrow().run();
        assertEquals("All tiers", page.options().getFirst().label());
        var settings = game.kernel().services().get(Settings.class);
        settings.set(Setting.toggle("dungeons.run_log.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        assertEquals("", totals("kuudra"));
        assertEquals(List.of("Kuudra"), page.tabs());
        assertEquals(1, page.rows(0).size());
    }

    @Test void dungeonAloneAndChatFallback() {
        game.kernel().services().get(Settings.class).set(Setting.toggle("dungeons.kuudra_records.enabled", true), false);
        game.kernel().features().refresh();
        run("F7", WON);
        game.services().installRankedPages(ignored -> false);
        assertEquals(1, lines("runs").size());
        window();
        assertEquals("", totals("runs"));
        assertEquals(List.of("Dungeon"), page.tabs());
    }

    @Test void localCalendarAndFullBook() {
        var zone = java.time.ZoneId.of("America/New_York");
        now = Instant.parse("2026-03-09T04:05:00Z").toEpochMilli();
        var books = new RunHistory.Books();
        books.dungeon = new RunLogBook();
        for (int i = 0; i < 99; i++) {
            books.dungeon.add(new Run(now - 86_400_000 + i * 600_000, "F7", i >= 89 ? 300 : 320,
                    305, "S+", true, 3, false, 1, "M"));
        }
        books.dungeon.add(new Run(now, "M3", 0, 180, "B", false, -1, false, -1, ""));
        page = new RunsPage(books, game.session().values(), game.kernel().services().get(Settings.class),
                () -> Instant.ofEpochMilli(now), zone, "", 0);
        var rows = page.rows(0);
        assertEquals(100, rows.size());
        assertEquals("Today", rows.getFirst().group());
        assertEquals("Yesterday", rows.get(1).group());
        assertEquals("Mar 7, 2026", rows.getLast().group());
        assertEquals("", rows.getFirst().gain());
        assertEquals("Mar 9, 2026 00:05", detail(rows.getFirst().id()));
        assertTrue(detail(rows.get(1).id()).contains("Mage ~3 secrets 1 death"));
        assertTrue(page.summary(0).toString().contains("20.0s faster"));
        page.options().getFirst().local().orElseThrow().run();
        assertEquals(99, page.rows(0).size());
        page.options().getFirst().local().orElseThrow().run();
        assertEquals(1, page.rows(0).size());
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
        assertEquals(List.of("F7 6m · 305 S+ · Mage · 14 secrets · 1 death · 2h ago"), lines("runs"));
        assertEquals("F7: 1 run · 1 S+ · best 6m · typical 6m", totals("runs f7"));
        assertEquals("No M7 runs yet.", totals("runs m7"));
        assertTrue(totals("runs f9").contains("Type a floor"));
    }

    @Test void lateDefeatLineMakesItAWin() {
        run("F7", LOST);
        assertEquals("1 run · 1 lost", totals("runs"));
        now += 3_000;
        chat(END);
        assertEquals("1 run", totals("runs"));
        assertEquals("F7: 1 run · best 6m · typical 6m", totals("runs 7"));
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
        assertEquals(List.of("F7 6m · 180 B · 2 deaths · just now"), lines("runs"));
    }

    @Test void joiningLateClaimsNoDeaths() {
        side("F7", "03m 00s");
        chat(" ☠ You were killed by Zombie Grunt and became a ghost.");
        now += 180_000;
        side("F7", "06m 00s");
        chat(WON);
        assertEquals(List.of("F7 6m · 305 S+ · just now"), lines("runs"));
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

    private static final class Party implements io.github.maltenn.skyblockultimate.api.skyblock.Party {
        private final Map<String, String> online = new HashMap<>();
        private String self = "Me";
        private String unlisted = "";
        private int requests;

        @Override public Optional<String> localName() { return Optional.ofNullable(self); }
        @Override public boolean available() { return true; }
        @Override public boolean refresh() { requests++; return true; }
        @Override public Optional<String> name(String uuid) { return Optional.ofNullable(online.get(uuid)); }
        @Override public Optional<String> uuid(String name) {
            if (name.equals(unlisted)) return Optional.empty();
            return online.keySet().stream().filter(id -> name.equals(online.get(id))).findFirst();
        }
        @Override public Optional<io.github.maltenn.skyblockultimate.api.world.Vec3> position(String uuid) { return Optional.empty(); }
    }

    private Party hollow(boolean known, String... others) {
        var party = new Party();
        game.services().setParty(party);
        game.forgetProfiles(true);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "kuudra", null));
        if (known) profile(1);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(" ⏣ Kuudra's Hollow (T5)"))));
        game.ticks(2);
        var members = new ArrayList<Facts.PartyInfo.Member>();
        members.add(new Facts.PartyInfo.Member(new UUID(0, 0).toString(), "LEADER", true));
        party.online.put(new UUID(0, 0).toString(), "Me");
        party.online.put(new UUID(0, 99).toString(), "NPC");
        for (String name : others) {
            String id = new UUID(0, members.size()).toString();
            party.online.put(id, name);
            members.add(new Facts.PartyInfo.Member(id, "MEMBER", false));
        }
        game.accept(new Facts.PartyInfo(true, members));
        return party;
    }

    private void down() {
        now += 161000;
        chat("KUUDRA DOWN!");
        game.ticks(2);
    }

    private String kuudra(String name) {
        return game.services().chatFilter().decide("Party Finder > " + name + " joined the group! (Combat Level 30)")
                .inserts().stream().flatMap(i -> i.spans().stream()).map(s -> s.text()).reduce("", String::concat);
    }

    @Test void namesAtDownAndBothFinders() {
        team("[200] Me (Mage XL)", "[88] Alex (Archer XX)", "[90] Jo (Mage XL)");
        run("F7", WON);
        var party = hollow(true, "Alex", "Sam", "Max");
        chat(KuudraCues.START.examples().getFirst());
        assertTrue(party.requests > 0);
        now += 161000;
        chat("KUUDRA DOWN!");
        party.online.clear();
        chat("KUUDRA DOWN!");
        game.ticks(2);
        String text = " · 1 Kuudra · last T5 2:41";
        for (String name : List.of("Alex", "Sam", "Max")) assertEquals(text, kuudra(name));
        assertEquals("", joined("Me"));
        assertEquals("", joined("NPC"));
        assertEquals(text, joined("Sam"));
        assertEquals(" · 1 run · last F7 S+", joined("alex"));
        assertEquals(joined("Alex"), kuudra("Jo"));
        var values = game.kernel().services().get(Values.class);
        assertEquals("1 run together · last F7 S+" + text, PlayedBefore.known(values, "Alex"));
        assertFalse(PlayedBefore.ACTIVE.running(values).orElseThrow().toString().contains("Alex"));
        assertFalse(totals("kuudra").contains("Alex"));
        var stream = values.publish(io.github.maltenn.skyblockultimate.api.text.DisplayMasks.STREAMER);
        stream.set(true);
        assertEquals("", kuudra("Alex"));
        assertEquals("", PlayedBefore.known(values, "Alex"));
        stream.close();
        game.kernel().services().get(Settings.class).set(RunLog.TOGETHER, false);
        assertEquals("", kuudra("Alex"));
        assertEquals("", PlayedBefore.known(values, "Alex"));
        game.kernel().services().get(Settings.class).set(RunLog.TOGETHER, true);
        assertEquals(text, kuudra("Alex"));
    }

    @Test void onlyProvenNamesAtTheEnd() {
        var party = hollow(true, "Alex", "Sam", "Lee");
        party.unlisted = "Lee";
        party.online.values().remove("Sam");
        down();
        assertEquals(" · 1 Kuudra · last T5", joined("Alex"));
        assertEquals("", joined("Sam"));
        assertEquals("", joined("Lee"));
        party.self = null;
        down();
        party.self = "Me";
        game.accept(new Facts.PartyInfo(false, List.of()));
        down();
        assertEquals(" · 1 Kuudra · last T5", joined("Alex"));
    }

    @Test void lateIdWarpForgetAndRestart() throws Exception {
        hollow(false, "Alex");
        down();
        profile(1);
        game.warp("mini3", "hub", "Banana", "691d6a3b-23ea-4541-80b5-771facc73b11");
        assertEquals(" · 1 Kuudra · last T5", joined("Alex"));
        profile(2);
        assertEquals("", joined("Alex"));
        profile(1);
        assertEquals(" · 1 Kuudra · last T5", joined("Alex"));
        assertTrue(totals("runs forget").contains("forgotten"));
        assertEquals("", joined("Alex"));
        try (var files = Files.walk(folder)) {
            var saved = files.filter(Files::isRegularFile).toList();
            assertTrue(saved.size() >= 2);
            for (var path : saved) assertFalse(Files.readString(path).contains("Alex"), path.toString());
        }
        start();
        hollow(true);
        assertEquals("", joined("Alex"));
        assertEquals(1L, game.session().values().get(KuudraRecords.RUNS).orElseThrow());
    }

    @Test void bothFeaturesAndPermissionMustBeOn() {
        hollow(true, "Alex");
        var settings = game.kernel().services().get(Settings.class);
        for (var setting : List.of(RunLog.TOGETHER, Setting.toggle("dungeons.run_log.enabled", true),
                Setting.toggle("dungeons.kuudra_records.enabled", true))) {
            settings.set(setting, false);
            game.kernel().features().refresh();
            game.ticks(2);
            down();
            settings.set(setting, true);
            game.kernel().features().refresh();
            game.ticks(2);
            assertEquals("", kuudra("Alex"));
        }
        down();
        assertEquals(" · 1 Kuudra · last T5", kuudra("Alex"));
        assertEquals(3L, game.session().values().get(KuudraRecords.RUNS).orElseThrow());
    }

    @Test void forgettingBetweenDownAndTimingDoesNotRestoreNames() {
        hollow(true, "Alex");
        chat("KUUDRA DOWN!");
        assertTrue(totals("runs forget").contains("forgotten"));
        game.ticks(2);
        assertEquals("", joined("Alex"));
        assertEquals(1L, game.session().values().get(KuudraRecords.RUNS).orElseThrow());
    }

    @Test void dungeonStillWorksWithKuudraOff() {
        game.kernel().services().get(Settings.class).set(Setting.toggle("dungeons.kuudra_records.enabled", true), false);
        game.kernel().features().refresh();
        team("[200] Me (Mage XL)", "[88] Alex (Archer XX)");
        run("F7", WON);
        assertEquals(" · 1 run · last F7 S+", joined("Alex"));
        assertEquals(joined("Alex"), kuudra("Alex"));
    }

    @Test void oldReadersAndDamagedNames() {
        hollow(true, "Alex");
        down();
        var tracker = game.services().trackers().tracker(Id.of("dungeons.kuudra_records"));
        String original = "1 1 0 0 0 -1 -1 -1 0\n" + now + " -1 -1";
        assertEquals(original, tracker.label("T5").orElseThrow(), "exact old header and three-field row");
        assertEquals(now + " Alex", tracker.label("mates5").orElseThrow());
        var mates = new KuudraMates();
        tracker.removeLabel("mates5");
        mates.load(tracker);
        assertEquals("", mates.summary("Alex"));
        tracker.setLabel("mates5", now + " Alex,no-name\n3 Sam\ninvalid");
        mates = new KuudraMates();
        mates.load(tracker);
        assertEquals("", mates.summary("Alex"));
        assertEquals("", mates.summary("Sam"));
        tracker.setLabel("T5", original + " 100");
        tracker.setLabel("mates5", now + " Alex");
        mates = new KuudraMates();
        mates.load(tracker);
        assertEquals("1 Kuudra · last T5", mates.summary("Alex"));
        assertEquals(100L, KuudraRecordBook.read(5, tracker.label("T5").orElseThrow()).newest(1).getFirst().coins());
    }

    @Test void mixedTiersAndRoomLimit() {
        var mates = new KuudraMates();
        for (int i = 1; i <= 100; i++)
            mates.add(new KuudraRecordRun(i, 2, 1000, 0, null), List.of("Sam"));
        mates.add(new KuudraRecordRun(101, 5, 12345L * 60000, 0, null), List.of("Sam"));
        assertEquals("101 Kuudra · last T5 12345:00", mates.summary("sam"));
        assertEquals(PlayedBefore.ROOM, mates.summary("Sam").length());
        mates.add(new KuudraRecordRun(102, 5, Long.MAX_VALUE, 0, null), List.of("Sam"));
        assertEquals("102 Kuudra · last T5", mates.summary("Sam"));
        mates.add(new KuudraRecordRun(103, 2, -1, -1, null), List.of());
        assertEquals("101 Kuudra · last T5", mates.summary("Sam"));
    }

    @Test void abandonedAttemptNeverCounts() {
        hollow(true, "Alex");
        chat(KuudraCues.START.examples().getFirst());
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "crimson_isle", null));
        down();
        assertEquals("", joined("Alex"));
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
