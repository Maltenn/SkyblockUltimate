package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonRooms.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DungeonRoomsTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private static final String A = "minecraft:stone", B = "minecraft:dirt", C = "minecraft:brick";
    private static final String AIR = "minecraft:air";
    private static final String BLUE = "minecraft:blue_terracotta";

    private static BlockArea column(int cell, String id) {
        var ids = new ArrayList<>(Collections.nCopies(129, AIR));
        ids.set(78, id);
        return new BlockArea(RoomGrid.centre(cell, 12), 1, 129, 1, ids);
    }

    private static int hash(String id) {
        return RoomCore.read(column(0, id).ids().reversed()).orElseThrow().hash();
    }

    @BeforeEach void start(@TempDir Path folder) {
        var catalog = Map.of(hash(A), new RoomCatalog.Room("Start", "entrance", "1x1", 0, 0),
                hash(B), new RoomCatalog.Room("First", "normal", "1x1", 6, 3),
                hash(C), new RoomCatalog.Room("Long", "rare", "1x2", 2, 0));
        var module = new GeneratedModule().modules().getFirst();
        var desc = module.features().stream().filter(f -> f.id().equals(Id.of("dungeons.rooms"))).findFirst().orElseThrow();
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new ModuleDescriptor(module.id(), Set.of(), List.of(desc)));
        values = game.kernel().services().get(Values.class);
        RoomReading.CATALOGS.put(values, catalog);
        settings = game.kernel().services().get(Settings.class);
        settings.set(HUD, true);
        game.services().triggers().listen(Id.of("dungeons.room_entered"), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("dungeon");
    }

    private void island(String id) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, id, null));
        game.ticks(5);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    private void read(int cell, BlockArea... areas) {
        var p = RoomGrid.centre(cell, 70);
        game.accept(new Facts.Entities("Me", p.x(), p.y(), p.z(),
                Arrays.stream(areas).map(AreaFact::encode).toList()));
        game.ticks(5);
    }

    private void visit(int cell, String id) {
        read(cell);
        read(cell);
        read(cell, column(cell, id));
        read(cell, column(cell, id));
    }

    @Test void twoFreshEqualColumnsThenRotation() {
        read(0);
        var first = game.session().mobs().areaRequests().getFirst();
        assertEquals(129, first.y());
        read(0, column(0, A));
        game.ticks(10);
        assertTrue(values.get(ROOM).isEmpty());
        read(0, column(0, B));
        assertTrue(values.get(ROOM).isEmpty());
        assertEquals(List.of(first), game.session().mobs().areaRequests());
        read(0, column(0, B));
        assertFalse(game.session().mobs().areaRequests().contains(first));
        assertEquals("First", values.get(ROOM).orElseThrow());
        assertEquals("normal", values.get(TYPE).orElseThrow());
        assertEquals("1x1", values.get(SHAPE).orElseThrow());
        assertEquals(6L, values.get(SECRETS).orElseThrow());
        assertEquals(3L, values.get(CRYPTS).orElseThrow());
        assertEquals((long) hash(B), values.get(CORE).orElseThrow());
        assertTrue(values.get(CARD).isPresent());
        for (var p : RoomFrame.corners(Set.of(0), 90)) {
            if (values.get(ROTATION).isPresent()) break;
            read(0, new BlockArea(p, 1, 1, 1, List.of(p.x() == -170 && p.z() == -200 ? BLUE : AIR)));
            game.ticks(5);
        }
        assertEquals(90L, values.get(ROTATION).orElseThrow());
        assertTrue(game.session().mobs().areaRequests().isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test void aRejoinKeepsTheRoomsOfTheRun() {
        side(100);
        visit(0, A);
        visit(1, B);
        assertEquals(1, events.size());
        rejoin(102);
        assertEquals(Map.of(0, "Start", 1, "First"), values.get(TABLE).orElseThrow().names());
        assertEquals(2L, values.get(COUNT).orElseThrow());
        visit(0, A);
        visit(1, B);
        assertEquals(1, events.size());
        // Another run on the same server.
        rejoin(5);
        assertTrue(values.get(TABLE).isEmpty());
        visit(0, A);
        visit(1, B);
        assertEquals(2, events.size());
    }

    private void rejoin(int elapsed) {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("dungeon");
        assertTrue(values.get(TABLE).isEmpty());
        side(elapsed);
        game.ticks(5);
    }

    private void side(int elapsed) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), java.util.stream.Stream.of("12/22/26 m1A",
                " \u23e3 The Catacombs (F7)", "Time Elapsed: " + elapsed / 60 + "m " + elapsed % 60 + "s")
                .map(GameText::of).toList()));
    }

    @Test void unknownStaysQuiet() {
        visit(0, A);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(SECRETS).isEmpty());
        visit(1, "minecraft:clay");
        assertEquals((long) hash("minecraft:clay"), values.get(CORE).orElseThrow());
        assertTrue(values.get(ROOM).isEmpty());
        assertTrue(values.get(INFO).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test void neighbourOnlyJoinsMatchingRoom() {
        visit(0, C);
        read(0, column(1, B));
        read(0, column(1, B));
        assertEquals(Map.of(0, "Long"), values.get(TABLE).orElseThrow().names());
        read(0, column(6, C));
        read(0, column(6, C));
        assertEquals(Set.of(0, 6), values.get(INFO).orElseThrow().cells());
        assertEquals(1L, values.get(COUNT).orElseThrow());
        settings.set(MAP_NAMES, false);
        game.ticks(5);
        assertTrue(values.get(TABLE).isEmpty());
        settings.set(MAP_NAMES, true);
        game.ticks(5);
        assertEquals(Map.of(0, "Long", 6, "Long"), values.get(TABLE).orElseThrow().names());
        visit(1, B);
        assertEquals(1, events.size());
    }

    @Test void baselineAndBoss() {
        visit(0, A);
        assertTrue(values.get(ROOM).isPresent());
        island("hub");
        assertTrue(values.get(ROOM).isEmpty());
        assertTrue(values.get(TABLE).isEmpty());
        island("dungeon");
        visit(0, A);
        assertTrue(events.isEmpty());
        visit(1, B);
        assertEquals(List.of(Map.of("room", "First", "type", "normal", "rotation", -1L, "previous", "Start")), events);
        read(0);
        read(1);
        assertEquals(1, events.size());
        assertEquals(2L, values.get(COUNT).orElseThrow());
        assertFalse(game.session().mobs().areaRequests().isEmpty());
        game.accept(DungeonsTest.chat(SplitCues.ENTRY.examples().getFirst()));
        game.ticks(10);
        assertTrue(game.session().mobs().areaRequests().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(COUNT).isEmpty());
        assertTrue(values.get(CORE).isEmpty());
        game.accept(DungeonsTest.chat(SplitCues.START.examples().getFirst()));
        game.ticks(5);
        visit(1, B);
        assertEquals(1L, values.get(COUNT).orElseThrow());
        assertEquals(1, events.size());
    }

    @Test void serverSwitchResetsEvenOnSameIsland() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m77CK"))));
        visit(0, A);
        visit(1, B);
        assertEquals(2L, values.get(COUNT).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m78CK"))));
        game.ticks(5);
        assertTrue(values.get(TABLE).isEmpty());
        visit(1, B);
        assertEquals(1L, values.get(COUNT).orElseThrow());
        assertEquals(1, events.size());
    }

    /** A long room lies one of two ways. The corner in reach tells which, blue or not. */
    @Test void aLongRoomAsksTheClayWhichWayItLies() {
        for (boolean blue : new boolean[] {true, false}) {
            var scan = new RoomScan(Map.of(hash(C), new RoomCatalog.Room("Long", "rare", "1x2", 1, 0)));
            var centre = RoomGrid.centre(0, 70);
            scan.step(0, centre, List.of());
            for (int t = 5; t <= 20; t += 5)
                scan.step(t, centre, List.of(column(t <= 10 ? 0 : 1, C)));
            assertNull(scan.current().info.frame(), "the shape alone does not tell");
            for (int t = 25; t <= 60 && scan.current().info.frame() == null; t += 5) {
                var asked = scan.requests().stream().filter(r -> !r.column()).toList();
                scan.step(t, centre, asked.stream().map(r -> new BlockArea(r.min(), 1, 1, 1,
                        List.of(blue == r.min().equals(new Vec3(-200, 90, -200)) ? BLUE : AIR))).toList());
            }
            assertEquals(blue ? new RoomFrame(-200, 90, -200, 0) : new RoomFrame(-138, 90, -170, 180), scan.current().info.frame());
            assertTrue(scan.requests().isEmpty());
        }
    }

    @Test void aSquareMayLieAnyOfFourWays() {
        var match = new RoomScan.Match(new RoomCatalog.Room("Square", "normal", "2x2", 1, 0), 90);
        match.add(1);
        match.add(7);
        assertNull(match.info.frame());
        match.add(6);
        assertEquals(Set.of(0, 1, 6, 7), match.info.cells(), "three cells are enough for the fourth");
        assertNull(match.info.frame());
        var corners = RoomFrame.corners(match.info.cells(), 90);
        assertEquals(corners, match.clay());
        match.probe(corners.get(0), false);
        match.probe(corners.get(1), false);
        assertNull(match.info.frame());
        match.probe(corners.get(3), false);
        assertEquals(new RoomFrame(-138, 90, -138, 180), match.info.frame(), "the one corner left");
        var other = new RoomScan.Match(new RoomCatalog.Room("Square", "normal", "2x2", 1, 0), 90);
        for (int cell : List.of(0, 1, 6)) other.add(cell);
        other.probe(corners.get(3), true);
        assertEquals(new RoomFrame(-200, 90, -138, 270), other.info.frame());
        // An L needs no look: the missing cell shows it.
        var bent = new RoomScan.Match(new RoomCatalog.Room("Bent", "normal", "L", 1, 0), 90);
        for (int cell : List.of(0, 1, 6)) bent.add(cell);
        assertEquals(new RoomFrame(-138, 90, -200, 90), bent.info.frame());
    }

    @Test void aMissingClayIsLookedForAgainEightTimes() {
        var scan = new RoomScan(Map.of(hash(B), new RoomCatalog.Room("First", "normal", "1x1", 1, 0)));
        var centre = RoomGrid.centre(0, 70);
        scan.step(0, centre, List.of());
        scan.step(5, centre, List.of(column(0, B)));
        scan.step(10, centre, List.of(column(0, B)));
        long tick = 10;
        for (int round = 1; round <= 8; round++) {
            for (int j = 0; j < 14; j++) {
                var reads = scan.requests().stream().map(r -> new BlockArea(r.min(), 1, 1, 1, List.of(AIR))).toList();
                scan.step(tick += 5, centre, reads);
                assertNull(scan.current().info.frame());
            }
            assertTrue(scan.requests().isEmpty());
            assertEquals(round, scan.current().rounds);
            // The next cell and back.
            scan.step(tick += 5, RoomGrid.centre(1, 70), List.of());
        }
        for (int j = 0; j < 4; j++) scan.step(tick += 5, centre, List.of());
        assertTrue(scan.requests().isEmpty());
    }

    @Test void unavailableClears() {
        visit(0, B);
        game.session().mobs().areasAvailable(false);
        game.ticks(5);
        assertTrue(game.session().mobs().areaRequests().isEmpty());
        for (var key : List.of(CORE, CARD, TABLE, COUNT, INFO, ROOM)) assertTrue(values.get(key).isEmpty());
    }

    @Test void rejectedBoxRetriesAfterTwentyTicks() {
        var p = new Vec3(1, 1, 1);
        var mobs = game.session().mobs();
        var full = mobs.watchArea(p, p.add(1023, 0, 0));
        var other = mobs.watchArea(p, p.add(1023, 0, 0));
        read(0);
        full.close();
        other.close();
        game.ticks(15);
        assertTrue(mobs.areaRequests().isEmpty());
        game.ticks(5);
        assertEquals(1, mobs.areaRequests().size());
    }

    @Test void boundedEvenWhenMissingReads() {
        visit(7, C);
        long prior = -10;
        var before = Set.<RoomScan.Request>of();
        var scan = new RoomScan(Map.of(hash(C), new RoomCatalog.Room("Long", "rare", "1x2", 1, 0)));
        for (long t = 0; t <= 200; t += 5) {
            scan.step(t, RoomGrid.centre(7, 70), List.of(column(7, C)));
            var active = scan.requests();
            assertTrue(active.stream().filter(RoomScan.Request::column).count() <= 3);
            assertTrue(active.stream().filter(r -> !r.column()).count() <= 4);
            for (var r : active) if (!before.contains(r)) {
                assertTrue(t - prior >= 10);
                prior = t;
            }
            before = Set.copyOf(active);
        }
        assertTrue(prior >= 190);
    }

    /** Under a high roof every corner is more than 40 blocks away. */
    @Test void aHighRoofIsReadFromTheFloor() {
        var ids = new ArrayList<>(Collections.nCopies(129, AIR));
        ids.set(123, B);
        var core = RoomCore.read(ids.reversed()).orElseThrow();
        assertEquals(135, core.top());
        var scan = new RoomScan(Map.of(core.hash(), new RoomCatalog.Room("High", "normal", "1x1", 1, 0)));
        var centre = RoomGrid.centre(0, 70);
        for (int t = 0; t <= 10; t += 5) scan.step(t, centre, t == 0 ? List.of() : List.of(new BlockArea(RoomGrid.centre(0, 12), 1, 129, 1, ids)));
        for (int t = 15; t <= 80 && scan.current().info.frame() == null; t += 5) {
            scan.step(t, centre, scan.requests().stream().map(r -> new BlockArea(r.min(), 1, 1, 1,
                    List.of(r.min().equals(new Vec3(-170, 135, -170)) ? BLUE : AIR))).toList());
        }
        assertEquals(new RoomFrame(-170, 135, -170, 180), scan.current().info.frame());
    }

    @Test void onlyTheRoofCornersAreAskedForBeyondTheUsualReach() {
        visit(0, B);
        for (var request : game.session().mobs().areaRequests()) {
            assertEquals(request.y() == 1, request.far());
        }
        assertTrue(game.session().mobs().areaRequests().stream().anyMatch(r -> r.far()));
    }

    /** The line of blocks between two squares is no room. In Marc's run of 2026-12-29 it emptied the reading 27 times. */
    @Test void aStepOnTheLineBetweenSquaresIsStillTheRoom() {
        visit(0, B);
        assertEquals("First", values.get(ROOM).orElseThrow());
        game.accept(new Facts.Entities("Me", -168.5, 70, -185, List.of()));
        game.ticks(20);
        assertEquals("First", values.get(ROOM).orElseThrow());
        assertEquals(6L, values.get(SECRETS).orElseThrow());
        read(1);
        assertTrue(values.get(ROOM).isEmpty(), "the next square is another room until it is known");
    }

}
