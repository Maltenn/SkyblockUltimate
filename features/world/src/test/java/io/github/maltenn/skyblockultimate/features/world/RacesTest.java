package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.Races.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.ui.ElementText;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RacesTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Waypoints points;
    private Vec3 feet = new Vec3(.5, 70, .5);
    private long now;
    private int queries;
    private boolean cancel;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> finishes = new ArrayList<>(), learned = new ArrayList<>(),
            ended = new ArrayList<>(), done = new ArrayList<>(), started = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of("world.races")))
                .findFirst().orElseThrow();
        assertTrue(feature.enabledByDefault());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(feature))).showNotices();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setInventory(match -> {
            queries++;
            return cancel && match.test(HikerFoodTest.stack("CANCEL_RACE_ITEM", "Cancel"));
        });
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        points = game.kernel().services().get(Waypoints.class);
        var triggers = game.services().triggers();
        triggers.listen(STARTED, started::add);
        triggers.listen(FINISHED, finishes::add);
        triggers.listen(LEARNED, learned::add);
        triggers.listen(ENDED, ended::add);
        triggers.listen(DONE, done::add);
        values.observe(Id.of("sbu.alert.line"), value -> value.ifPresent(s -> lines.add(s.toString())));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dungeon_hub");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void area(String text) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + text))));
    }

    private void lift() { game.accept(new Facts.Chat(GameText.of(RacePatterns.LOCKED.examples().getFirst()), false)); }

    private void bar(int seconds) {
        game.accept(new Facts.Chat(GameText.of("WINDY LEDGE RACE 00:" + (seconds < 10 ? "0" : "")
                + seconds + ".000"), true));
    }

    private void end() {
        for (int i = 0; i < 3; i++) game.accept(new Facts.Chat(GameText.of("other"), true));
    }

    private RaceCard card() { return values.get(RaceCard.KEY).orElseThrow(); }

    private void quiet() {
        assertTrue(values.get(RaceCard.KEY).isEmpty());
        assertTrue(values.get(NAME).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    private void move(int x, int seconds) {
        feet = new Vec3(x + .5, 70, .5);
        now += 1000L * seconds;
        game.ticks(5);
    }

    private void walk(int step) {
        for (int i = 1; i <= 5; i++) {
            move(i * 8, step);
            bar(i * step);
        }
        end();
    }

    @Test
    void learnsThenGuidesAndCompares() {
        quiet();
        bar(0);
        assertEquals("Windy Ledge", card().name());
        assertTrue(card().recording());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        walk(3);
        assertEquals(15000L, finishes.getFirst().get("millis"));
        assertEquals(1, lines.size());
        assertEquals(1, learned.size());
        assertEquals("Race Windy Ledge 6", points.savedOn("dungeon_hub").getLast().name());
        game.ticks(101);
        quiet();
        move(0, 1);
        bar(0);
        assertEquals(6L, values.get(STOPS).orElseThrow());
        assertFalse(game.services().worldShapes().shapes().isEmpty());
        SafeMarks.check(game, 0x66FF99, Tone.SUCCESS);
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "race".equals(group.category())));
        game.ticks(2);
        move(8, 2);
        bar(2);
        assertEquals(-1000L, card().delta());
        for (int i = 2; i <= 5; i++) {
            move(8 * i, 2);
            bar(i * 2);
        }
        end();
        assertEquals(2, learned.size());
        assertEquals(10000L, card().best());
        assertEquals(-5000L, card().delta(), "the finish shows the time against the old best");
        move(0, 1);
        bar(0);
        walk(3);
        assertEquals(2, learned.size());
        assertEquals(5000L, finishes.getLast().get("delta"));
        assertEquals(5000L, card().delta());
        settings.set(RECORD, "next_run");
        move(0, 1);
        bar(0);
        walk(4);
        assertEquals("record", learned.getLast().get("how"));
        assertEquals("off", settings.get(RECORD));
        assertEquals(10000L, card().best());
    }

    private static final String PREFIX = "§3§lRIFT RACING §r";
    private static final String START = PREFIX + "§eRace started! Good luck!";
    private static final String FINISH = PREFIX + "§eRace finished in 00:36.539!";
    private static final String PB = PREFIX + "§eRace finished in §r§300:32.794§r§e! §r§3§lPERSONAL BEST!";

    private void chat(String line) {
        game.accept(new Facts.Chat(new GameText(line.replaceAll("§.", ""), line), false));
    }

    @Test
    void guntherLearnsAndUsesExactServerTimes() {
        location("rift");
        area("West Village");
        chat(START);
        assertTrue(card().recording());
        for (int i = 1; i <= 5; i++) move(i * 8, 7);
        assertEquals(35000, card().millis());
        chat(FINISH);
        assertEquals(36539, card().best());
        assertEquals(36539, card().millis());
        assertEquals("Race Gunther 6", points.savedOn("rift").getLast().name());
        assertTrue(points.savedOn("dungeon_hub").isEmpty());
        game.ticks(101);
        quiet();
        move(0, 1);
        chat(START);
        assertEquals(2, card().runs());
        assertEquals(6, card().splits());
        assertEquals("learned", card().source());
        game.ticks(2);
        area("Infested House");
        move(8, 6);
        assertEquals(3, card().stop());
        assertEquals(-1000L, card().delta());
        assertFalse(game.services().worldShapes().shapes().isEmpty());
        for (int i = 2; i <= 5; i++) move(i * 8, 6);
        chat(PB);
        assertEquals(32794, card().best());
        assertEquals(-3745L, card().delta());
        assertEquals(2, learned.size());
        assertEquals(true, finishes.getLast().get("best"));
        assertTrue(game.services().renderLimits().current().local().players().isEmpty());
        chat(START);
        chat(FINISH);
        assertEquals(32794, card().best());
        assertEquals(3745L, card().delta());
        assertEquals(0, queries);
    }

    @Test
    void riftIgnoresPartialQuotedAndCancelledAttempts() {
        chat(START);
        quiet();
        location("the_rift");
        area("Wyld Woods");
        chat(START);
        quiet();
        area("West Village");
        chat("[VIP] Friend: " + START);
        bar(40);
        chat(PB);
        quiet();
        for (String reason : List.of("", " Time limit reached!", " You left the racing area!", " You used an item!")) {
            chat(START);
            chat("[VIP] Friend: " + PB);
            assertTrue(card().recording());
            chat(PREFIX + "§cRace cancelled!" + reason);
            quiet();
            assertTrue(game.services().renderLimits().current().local().players().isEmpty());
        }
        assertEquals(4, ended.size());
        chat(START);
        area("Wyld Woods");
        quiet();
        area("West Village");
        chat(START);
        move(8, 5);
        game.warp("mini2B", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        area("West Village");
        chat(PB);
        quiet();
        chat(START);
        assertEquals(7, card().runs());
        assertEquals(0, card().best());
        assertTrue(lines.isEmpty() && finishes.isEmpty() && learned.isEmpty());
    }

    @Test
    void guntherKeepsOldHubLabelsAndAttemptsSeparate() {
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("world_races"));
        tracker.setLabel("best.gunther", "12345,0");
        tracker.setLabel("index", "best.gunther");
        game.accept(new Facts.Chat(GameText.of("GUNTHER RACE 00:01.000"), true));
        assertEquals(12345, card().best());
        location("rift");
        area("West Village");
        chat(START);
        assertEquals(1, card().runs());
        assertEquals(0, card().best());
        chat(PB);
        assertEquals(32794, card().best());
        assertEquals("12345,0", tracker.label("best.gunther").orElseThrow());
    }

    @Test
    void raceWindowFollowsTargetAndKeepsPartyWithoutRequests() {
        game.services().setParty(new Party() {
            public boolean available() { return true; }
            public boolean refresh() { throw new AssertionError("passive only"); }
            public Optional<String> name(String uuid) { return Optional.of("Friend"); }
            public Optional<String> uuid(String name) { return Optional.empty(); }
            public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        location("rift");
        area("West Village");
        points.put("the_rift", new Waypoint("Race Gunther 1", 0, 70, 0, -1));
        points.put("the_rift", new Waypoint("Race Gunther 2", 12, 70, 0, -1));
        chat(START);
        var limits = game.services().renderLimits();
        assertTrue(limits.current().local().players().isEmpty());
        game.accept(new Facts.PartyInfo(true, List.of(new Facts.PartyInfo.Member(
                "00000000-0000-4000-8000-000000000002", "MEMBER", false))));
        assertEquals(Set.of("friend"), limits.current().local().keepPlayers());
        assertTrue(limits.current().local().players().iterator().next().contains(feet));
        game.ticks(2);
        var box = limits.current().local().players().iterator().next();
        assertFalse(box.contains(feet));
        assertTrue(box.contains(feet.add(12, 0, 0)));
        settings.set(HIDE_PLAYERS, false);
        assertTrue(limits.current().local().players().isEmpty());
        settings.set(HIDE_PLAYERS, true);
        assertFalse(limits.current().local().players().isEmpty());
        chat(FINISH);
        assertTrue(limits.current().local().players().isEmpty());
    }

    private void imported() {
        points.put("dungeon_hub", new Waypoint("Race Windy Ledge 1", 0, 70, 0, -1));
        points.put("dungeon_hub", new Waypoint("Race Windy Ledge 2", 40, 70, 0, -1));
    }

    @Test
    void continuousWalkAndRouteChangeKeepTimeButNotSplits() {
        bar(0);
        for (int i = 1; i <= 60; i++) {
            feet = new Vec3(.5 + i * 40.0 / 60, 70, .5);
            now += 250;
            if (i % 4 == 0) bar(i / 4);
            game.ticks(5);
        }
        end();
        assertTrue(card().splits() >= 6);
        points.put("dungeon_hub", new Waypoint("Race Windy Ledge 2", 14, 70, 0, -1));
        bar(0);
        assertEquals(15000L, card().best());
        assertEquals(0, card().splits());
        assertEquals("imported", card().source());
    }

    @Test
    void differentNameEvenAtSameTimeStartsFresh() {
        bar(1);
        game.accept(new Facts.Chat(GameText.of("KING'S ROAD RACE 00:01.000"), true));
        assertEquals("King's Road", card().name());
        assertEquals(2, started.size());
        assertTrue(lines.isEmpty());
    }

    @Test
    void liveImportOverlayAndCancel() {
        bar(1);
        imported();
        assertEquals("imported", card().source());
        assertEquals(2, card().count());
        cancel = true;
        end();
        game.ticks(19);
        assertEquals(1, queries);
        bar(2);
        move(10, 2);
        bar(4);
        cancel = false;
        end();
        assertEquals(1, started.size());
        assertEquals(1, ended.size());
        assertTrue(lines.isEmpty() && learned.isEmpty());
        quiet();
    }

    @Test
    void overlayTimesOut() {
        cancel = true;
        bar(1);
        end();
        now += 10000;
        game.ticks(20);
        quiet();
        assertEquals(1, ended.size());
    }

    @Test
    void partialAndLobbyChangesStaySilent() {
        bar(40);
        assertEquals(true, started.getFirst().get("partial"));
        move(40, 10);
        bar(50);
        end();
        assertTrue(finishes.isEmpty() && learned.isEmpty());
        bar(1);
        assertTrue(values.get(BEST).isEmpty());
        location("hub");
        location("dungeon_hub");
        quiet();
        assertTrue(lines.isEmpty());
    }

    @Test
    void historyIsBoundedAndFolded() {
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("world_races"));
        var history = new RaceHistory(tracker);
        for (int i = 1; i <= 33; i++) history.save("Race " + i, new RaceBook.Best(i, 0, Map.of()));
        assertEquals(0, history.read("race 1", null).millis());
        assertEquals(2, history.read("race 2", null).millis());
        assertEquals(33, new RaceHistory(tracker).read("RACE 33", null).millis());
    }

    @Test
    void switchesClearOnlyLiveState() {
        imported();
        bar(1);
        settings.set(GUIDE, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(GUIDE, true);
        assertFalse(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "race".equals(group.category())));
        settings.set(Setting.toggle("world.races.enabled", true), false);
        game.kernel().features().refresh();
        quiet();
        assertEquals(2, points.savedOn("dungeon_hub").size());
        assertTrue(values.get(STOPS).isEmpty());
    }

    private static final DescentWay TOP = DescentWay.BUNDLED.getFirst();

    private void stand(DescentWay way, int stop) {
        var block = way.route().stops().get(stop).waypoint();
        feet = new Vec3(block.x() + .5, block.y() + 1, block.z() + .5);
        now += 2000;
        game.ticks(10);
    }

    /** From one stop to another, with the sidebar's area changing on the way. */
    private void descend(DescentWay way, int from, int to) {
        for (int i = from; i <= to; i++) {
            stand(way, i);
            if (i < to) area(DescentLayers.NAMES.get(way.layer(i) - 1));
        }
    }

    private void top() {
        location("mining_2");
        area("Lapis Quarry");
        stand(TOP, 2);
    }

    @Test
    void theWayDownWaitsForALockedLiftAndEndsAtRhys() {
        area("Lapis Quarry");
        lift();
        quiet();
        top();
        quiet();
        lift();
        assertEquals(1, card().layer());
        assertEquals("Redstone Caverns", card().next());
        assertEquals("built in", card().source());
        assertEquals(3, card().stop());
        assertEquals(52, card().count());
        assertFalse(card().recording());
        assertFalse(game.services().worldShapes().shapes().isEmpty());
        assertTrue(lines.isEmpty());
        descend(TOP, 2, 24);
        area("Piglin's Den");
        assertEquals(2, card().layer());
        descend(TOP, 24, 50);
        assertEquals(4, card().layer());
        assertTrue(done.isEmpty(), "the Diamond Reserve is not Rhys yet");
        stand(TOP, 51);
        assertEquals(1, done.size());
        assertEquals(true, done.getFirst().get("best"));
        assertEquals(List.of("Deep Caverns · bottom reached"), lines);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(learned.isEmpty() && points.savedOn("mining_2").isEmpty(), "a stroll does not replace the way");
        game.ticks(101);
        quiet();
    }

    @Test
    void aFallGoesOnFromBelowAndNeverBackUp() {
        top();
        lift();
        descend(TOP, 2, 7);
        // Off the edge beside stop 8, far from every other stop.
        feet = new Vec3(-73, 99, -440);
        game.ticks(20);
        int next = card().stop() - 1;
        assertTrue(next > 7 && TOP.route().stops().get(next).waypoint().y() <= 100, "stop " + next);
        // Down a shaft into the next layer.
        for (int i = 1; i <= 10; i++) {
            feet = new Vec3(-73 + 4.2 * i, 99 - 2.5 * i, -440 - 3 * i);
            game.ticks(2);
        }
        game.ticks(20);
        area("Redstone Caverns");
        assertEquals(2, card().layer());
        assertTrue(TOP.layer(card().stop() - 1) == 2);
        assertTrue(TOP.route().stops().get(card().stop() - 1).waypoint().y() <= 75);
        int below = card().stop();
        // Two steps back over a border keep the guide.
        area("Lapis Quarry");
        area("Redstone Caverns");
        game.ticks(20);
        assertTrue(card().stop() >= below - 1);
        assertTrue(lines.isEmpty());
    }

    @Test
    void aLiftHalfwayDownHasItsOwnWayAndNoRecord() {
        var way = DescentWay.BUNDLED.getLast();
        location("mining_2");
        area("Slimehold");
        stand(way, 0);
        lift();
        assertEquals(3, card().layer());
        assertEquals(25, card().count());
        descend(way, 0, 24);
        assertEquals(1, done.size());
        assertEquals(false, done.getFirst().get("best"));
        assertTrue(values.get(BEST).isEmpty());
        game.ticks(101);
        // At the bottom nothing is left to show.
        lift();
        quiet();
    }

    @Test
    void goingBackUpByLiftOrDoingOtherThingsEndsIt() {
        top();
        lift();
        descend(TOP, 2, 20);
        assertEquals(2, card().layer());
        stand(TOP, 3);
        area("Lapis Quarry");
        quiet();
        lift();
        assertEquals(1, card().layer());
        game.ticks(10);
        now += 299_000;
        game.ticks(5);
        assertTrue(values.get(RaceCard.KEY).isPresent());
        now += 2_000;
        game.ticks(5);
        quiet();
        assertTrue(lines.isEmpty());
    }

    @Test
    void alwaysStartsAtTheTopAndOffStops() {
        settings.set(DESCENT, "always");
        top();
        assertEquals(1, card().layer());
        settings.set(DESCENT, "off");
        quiet();
        lift();
        quiet();
    }

    private void profile(int number) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + number), false));
    }

    /** A warp to the Deep Caverns names the area first and the profile a moment later. */
    @Test
    void alwaysStaysWhenTheProfileArrivesAfterTheArea() {
        settings.set(DESCENT, "always");
        profile(1);
        game.kernel().services().get(Trackers.class).tracker(Id.of("world_races"))
                .setLabel("best.deep_caverns.deep caverns", "90000,0");
        profile(2);
        feet = TOP.route().stops().getFirst().waypoint().center();
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mining_2");
        area("Lapis Quarry");
        game.ticks(20);
        assertEquals(1, card().layer());
        assertEquals(0, card().best());
        profile(1);
        game.ticks(20);
        assertEquals(1, card().layer());
        assertEquals(1, card().runs());
        assertEquals(90000, card().best());
        profile(2);
        quiet();
    }

    @Test
    void theOwnWayWinsAndRemovingItBringsTheBuiltInBack() {
        points.put("mining_2", new Waypoint("Deep Caverns Descent 1", -28, 108, -387, -1));
        points.put("mining_2", new Waypoint("Deep Caverns Descent 2", -40, 11, -411, -1));
        top();
        lift();
        assertEquals("imported", card().source());
        assertEquals(2, card().count());
        points.remove("mining_2", "Deep Caverns Descent 2");
        assertEquals("built in", card().source());
        assertEquals(52, card().count());
        // Recorded on request only.
        settings.set(RECORD, "next_run");
        assertTrue(card().recording());
        descend(TOP, 2, 51);
        assertEquals("Deep Caverns", learned.getFirst().get("race"));
        assertEquals("record", learned.getFirst().get("how"));
        assertEquals("off", settings.get(RECORD));
        assertTrue(points.savedOn("mining_2").size() > 20);
        game.ticks(101);
        stand(TOP, 2);
        area("Lapis Quarry");
        lift();
        assertEquals("learned", card().source());
    }

    /** Up to alpha.16 recorded and imported groups lay under our own id, where no waypoint command reaches them. */
    @Test
    void aGroupUnderTheOldIslandNameMovesToTheLiveOne() {
        points.put("deep_caverns", new Waypoint("Deep Caverns Descent 1", -28, 108, -387, -1));
        points.put("deep_caverns", new Waypoint("Deep Caverns Descent 2", -40, 11, -411, -1));
        points.put("deep_caverns", new Waypoint("Home", 1, 2, 3, -1));
        top();
        lift();
        assertEquals("imported", card().source());
        assertEquals(List.of("Deep Caverns Descent 1", "Deep Caverns Descent 2"),
                points.savedOn("mining_2").stream().map(Waypoint::name).toList());
        assertEquals(List.of("Home"), points.savedOn("deep_caverns").stream().map(Waypoint::name).toList());
        points.remove("mining_2", "Deep Caverns Descent 2");
        assertEquals("built in", card().source());
    }

    private void menu(String item) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Lift"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(7, "minecraft:paper", null, 1,
                GameText.of(item), List.of()))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void theLiftMenuMustShowLayersAndMissTheLast() {
        top();
        menu("Diamond Reserve");
        quiet();
        // Not the destinations: a chapter menu, say.
        menu("Chapter I");
        quiet();
        menu("Lapis Quarry");
        assertEquals(1, card().layer());
        assertTrue(lines.isEmpty());
    }

    @Test
    void attemptsAndLearnedRouteSurviveAWarp() {
        bar(0);
        walk(2);
        assertEquals(1, learned.size());
        game.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.warp("mini3C", "dungeon_hub", "Apple", "00000000-0000-0000-0000-000000000001");
        feet = new Vec3(.5, 70, .5);
        bar(0);
        assertEquals(2, card().runs());
        assertEquals("learned", card().source());
    }

    private String hubRace = "PRECURSOR RUINS";
    private int time;

    private RouteBook.Route way() { return RaceWays.of(hubRace); }

    private int size() { return way().stops().size(); }

    private void time(int seconds) {
        time = seconds;
        game.accept(new Facts.Chat(GameText.of("%s RACE %02d:%02d.000".formatted(hubRace, seconds / 60, seconds % 60)), true));
    }

    /** Onto a stop of the built-in route, two seconds after the one before. */
    private void hop(int number) {
        feet = way().stops().get(number - 1).waypoint().center().add(0, .5, 0);
        now += 2000;
        game.ticks(5);
        time(time + 2);
        game.ticks(35);
    }

    private void race(int from, int to) {
        for (int i = from; i <= to; i++) hop(i);
    }

    private void begin(String name) {
        game.ticks(101);
        hubRace = name;
        feet = way().stops().getFirst().waypoint().center().add(0, .5, 0);
        time(0);
        game.ticks(40);
    }

    private boolean drawn(int number) {
        return game.services().worldShapes().shapes().stream().anyMatch(shape -> shape instanceof Shape.Label label
                && label.text().startsWith(number + " · Race"));
    }

    @Test
    void theFirstRunOfEachRaceHasARoute() {
        for (String name : List.of("PRECURSOR RUINS", "GIANT MUSHROOM", "CRYSTAL CORE")) {
            begin(name);
            assertEquals("built in", card().source());
            assertFalse(card().recording());
            assertEquals(2, card().stop(), "a player who waits at the start");
            assertTrue(drawn(2));
            int before = 2;
            for (int i = 2; i < size(); i++) {
                hop(i);
                assertTrue(card().stop() > i && card().stop() <= i + 3 && card().stop() >= before, name + " " + i);
                assertTrue(drawn(card().stop()));
                before = card().stop();
            }
            hop(size());
            assertTrue(game.services().worldShapes().shapes().isEmpty(), "the timer runs, so nothing is done");
            assertTrue(finishes.isEmpty());
            end();
            assertEquals(1, finishes.size());
            assertEquals(1000L * time, card().best());
            assertTrue(card().splits() > 30);
            assertEquals(1, lines.size());
            finishes.clear();
            lines.clear();
        }
        assertTrue(learned.isEmpty() && points.savedOn("dungeon_hub").isEmpty(), "an ordinary run does not replace it");
        begin("CRYSTAL CORE");
        hop(2);
        assertEquals(0L, card().delta());
    }

    @Test
    void theOwnRaceRouteWinsAndRemovingItBringsTheBuiltInBack() {
        begin("PRECURSOR RUINS");
        settings.set(RECORD, "next_run");
        assertTrue(card().recording());
        race(2, 46);
        end();
        assertEquals("record", learned.getFirst().get("how"));
        assertEquals("off", settings.get(RECORD));
        long best = card().best();
        begin("PRECURSOR RUINS");
        assertEquals("learned", card().source());
        assertTrue(card().splits() > 0);
        for (var point : List.copyOf(points.savedOn("dungeon_hub"))) points.remove("dungeon_hub", point.name());
        assertEquals("built in", card().source());
        assertEquals(46, card().count());
        assertEquals(best, card().best());
        assertEquals(0, card().splits(), "splits belong to the other route");
    }

    /** Down by falling, back by whatever way: we know none, and the time is no match for the way out alone. */
    @Test
    void aRaceWithTheWayBackGoesOnPastTheEnd() {
        begin("PRECURSOR RUINS");
        race(2, 46);
        end();
        long out = card().best();
        begin("PRECURSOR RUINS");
        race(2, 46);
        assertEquals(out, card().best());
        for (int i = 45; i > 1; i--) {
            hop(i);
            assertTrue(game.services().worldShapes().shapes().isEmpty(), "back at " + i);
        }
        assertEquals(0, card().count());
        assertFalse(card().recording());
        assertEquals(0, card().best());
        assertEquals(1, finishes.size());
        hop(1);
        end();
        assertEquals(2, finishes.size());
        assertEquals(1000L * time, card().best());
        assertTrue(lines.getLast().startsWith("Precursor Ruins and back · "));
        // Given up on the way back: no time.
        begin("PRECURSOR RUINS");
        assertEquals(out, card().best());
        race(2, 46);
        hop(40);
        hop(30);
        end();
        assertEquals(2, finishes.size());
        assertEquals(1, ended.size());
        assertTrue(learned.isEmpty());
        quiet();
    }

    /** A recording of the way out and back is the only route for that category: it is timed against its own runs. */
    @Test
    void aRecordedWayOutAndBackHasItsOwnBest() {
        begin("PRECURSOR RUINS");
        race(2, 46);
        end();
        long out = card().best();
        for (boolean record : List.of(true, false)) {
            begin("PRECURSOR RUINS");
            if (record) settings.set(RECORD, "next_run");
            race(2, 46);
            for (int i = 45; i >= 1; i--) hop(i);
            end();
        }
        assertEquals("record", learned.getFirst().get("how"));
        assertEquals("learned", card().source());
        assertEquals(1000L * time, card().best());
        assertEquals(0L, card().delta(), "against the first way out and back, not the way out");
        assertTrue(lines.getLast().startsWith("Precursor Ruins and back · "), lines.getLast());
        begin("PRECURSOR RUINS");
        assertTrue(card().splits() > 0);
        for (var point : List.copyOf(points.savedOn("dungeon_hub"))) points.remove("dungeon_hub", point.name());
        assertEquals(out, card().best(), "the way out keeps its own");
    }

    @Test
    void skippedStopsAFallAndThePearlToTheEnd() {
        begin("GIANT MUSHROOM");
        race(2, 12);
        hop(30);
        assertEquals(31, card().stop());
        // Off the course: the stop stays, and coming back further up goes on from there.
        feet = new Vec3(40.5, 5, 60.5);
        game.ticks(40);
        assertEquals(31, card().stop());
        hop(25);
        assertEquals(26, card().stop());
        // Running past close stops without a pause, after a skip.
        for (int i = 44; i < 60; i++) {
            Vec3 a = way().stops().get(i - 1).waypoint().center(), b = way().stops().get(i).waypoint().center();
            for (int s = 0; s < 10; s++) {
                feet = new Vec3(a.x() + (b.x() - a.x()) * s / 10, a.y() + .5 + (b.y() - a.y()) * s / 10,
                        a.z() + (b.z() - a.z()) * s / 10);
                game.ticks(1);
            }
            if (i > 48) assertTrue(card().stop() > i, i + " shows " + card().stop());
        }
        begin("CRYSTAL CORE");
        race(2, 5);
        feet = way().stops().getLast().waypoint().center().add(0, .5, 0);
        game.ticks(2);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        time(time + 1);
        end();
        assertEquals(1, finishes.size());
    }

    @Test
    void racesWithOneStartKeepTheirOwnStopsAndAWarpEndsTheRun() {
        begin("GIANT MUSHROOM");
        race(2, 12);
        assertEquals(63, card().count());
        begin("CRYSTAL CORE");
        assertEquals(50, card().count());
        race(2, 27);
        assertEquals(28, card().stop());
        game.warp("mini2B", "dungeon_hub", "Apple", "00000000-0000-0000-0000-000000000001");
        quiet();
        hubRace = "CRYSTAL CORE";
        time(time + 1);
        assertEquals(50, card().count());
        end();
        assertTrue(finishes.isEmpty() && lines.isEmpty());
        begin("CRYSTAL CORE");
        assertEquals("built in", card().source());
    }

    @Test
    void timesFromBeforeTheBuiltInRoutesStay() {
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("world_races"));
        tracker.setLabel("best.precursor ruins", "61000,12345,0,0,1,2000");
        tracker.setLabel("best.crystal core", "71000,0");
        tracker.setLabel("index", "best.precursor ruins,best.crystal core");
        begin("PRECURSOR RUINS");
        assertEquals(61000, card().best());
        assertEquals(0, card().splits());
        begin("CRYSTAL CORE");
        assertEquals(71000, card().best());
    }

    private String text(boolean details) {
        try (var expanded = values.publish(HudWidget.EXPANDED)) {
            expanded.set(details);
            return ElementText.of(game.hud().widget(Id.of("world.races")).content().apply(values));
        }
    }

    @Test
    void theCardComparesWithTheBestRun() {
        assertEquals("", text(true));
        bar(0);
        assertEquals("Windy Ledge  0:00.0 | Recording your way", text(false));
        assertEquals("Windy Ledge  0:00.0 | 1 run | Recording your way", text(true));
        walk(3);
        game.ticks(101);
        assertEquals("", text(false));
        move(0, 1);
        bar(0);
        game.ticks(2);
        move(8, 2);
        bar(2);
        assertEquals("Windy Ledge  0:02.0 | Ahead  −1.0s | Checkpoint  3/6 | Best  0:15.000", text(false));
        assertEquals("Windy Ledge  0:02.0 | Ahead  −1.0s | Checkpoint  3/6 | Best  0:15.000 · 2 runs"
                + " | 6 checkpoints, learned · 6 best splits", text(true));
        move(16, 4);
        bar(6);
        assertTrue(text(false).contains("Even  +0.0s"), text(false));
        move(24, 5);
        bar(11);
        assertTrue(text(false).contains("Behind  +2.0s"), text(false));
    }
}
