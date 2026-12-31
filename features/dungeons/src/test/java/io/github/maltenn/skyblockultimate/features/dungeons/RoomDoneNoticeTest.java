package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import io.github.maltenn.skyblockultimate.api.world.MapPicture;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoomDoneNoticeTest {
    private final DungeonMap feature = new DungeonMap();
    private final MapFixtures map = new MapFixtures().tile(0, GREEN).tile(1, 63).tile(2, 63).mark(1, "frame");
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private MapPicture picture;
    private long version;

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var desc = module.features().stream().filter(f -> f.id().equals(Id.of("dungeons.map"))).findFirst().orElseThrow();
        var copy = new FeatureDescriptor(desc.id(), desc.scope(), desc.rating(), desc.enabledByDefault(),
                () -> feature, desc.settings());
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), Set.of(), List.of(copy))).showNotices();
        game.services().setDungeonMaps(new DungeonMaps() {
            @Override public boolean available() { return true; }
            @Override public Optional<MapPicture> latest() { return Optional.ofNullable(picture); }
            @Override public Subscription watch() { return () -> {}; }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(DungeonMap.ROOM_DONE, "both");
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.kernel().services().get(Triggers.class).listen(Id.of("dungeons.room_done"), events::add);
        warp("mini1A", "dungeon");
    }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16").ticks(5);
    }

    private void send() {
        picture = map.picture(++version);
        game.ticks(5);
    }

    private void check(int color) {
        map.check(1, color);
        send();
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test void onlyOwnWhiteOnceWithoutExtraDecodes() {
        send();
        map.check(2, WHITE);
        send();
        assertTrue(lines.isEmpty());
        check(WHITE);
        game.ticks(100);
        assertEquals(List.of("Room cleared"), lines);
        assertEquals(List.of(Map.of("type", "normal", "state", "white")), events);
        assertEquals(3, feature.decodes);
        assertTrue(game.alerts().isEmpty());
    }

    @Test void enteringOnTheCheckUsesNewPosition() {
        send();
        map.markers.clear();
        map.mark(2, "frame").check(2, GREEN);
        send();
        assertEquals(List.of("All secrets found"), lines);
    }

    @Test void graceUsesNameOfRoomLeft() {
        try (var table = values.publish(DungeonRooms.TABLE)) {
            table.set(new DungeonRooms.Table(Map.of(1, "Altar", 2, "Other")));
            send();
            map.markers.clear();
            map.mark(2, "frame");
            send();
            now = now.plusMillis(1900);
            check(WHITE);
            check(GREEN);
        game.readLines();
            assertEquals(List.of("Room cleared · Altar", "All secrets · Altar"), lines);
            assertEquals(Map.of("type", "normal", "state", "green", "room", "Altar"), events.getLast());
        }
    }

    @Test void puzzleLabelWinsWhenAvailableWithoutDelayingWhite() {
        map.tile(1, 66);
        try (var table = values.publish(DungeonRooms.TABLE); var board = values.publish(MapPuzzleLinks.BOARD)) {
            table.set(new DungeonRooms.Table(Map.of(1, "Table name")));
            board.set(boardWith(PuzzleEntry.State.OPEN));
            send();
            board.set(boardWith(PuzzleEntry.State.SOLVED));
            check(WHITE);
            assertEquals(List.of("Room cleared · Table name"), lines);
            now = now.plusSeconds(4);
            check(GREEN);
        game.readLines();
            assertEquals("All secrets · Ice Fill", lines.getLast());
            assertEquals(Map.of("type", "puzzle", "state", "green", "room", "Ice Fill"), events.getLast());
        }
    }

    private MapPuzzleLinks.Board boardWith(PuzzleEntry.State state) {
        return new MapPuzzleLinks.Board(List.of(new PuzzleEntry("Ice Fill", "ice", state, "", 0, 0)));
    }

    @Test void warpSilentlyReestablishesWhiteThenReportsGreen() {
        send();
        check(WHITE);
        assertEquals(List.of("Room cleared"), lines);
        assertEquals(1, events.size());
        warp("mini2A", "hub");
        warp("mini3A", "dungeon");
        send();
        assertEquals(1, events.size());
        assertEquals(1, lines.size());
        check(GREEN);
        game.readLines();
        assertEquals(List.of("Room cleared", "All secrets found"), lines);
        assertEquals(2, events.size());
    }

    @Test void joinAndSlotLossAreSilentEvenOnFlicker() {
        check(WHITE);
        check(63);
        check(WHITE);
        assertTrue(events.isEmpty());
        picture = null;
        game.ticks(5);
        check(GREEN);
        check(63);
        check(GREEN);
        assertTrue(lines.isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test void missingMapDropsGraceAndStartForgetsOldChecks() {
        send();
        picture = null;
        game.ticks(5);
        map.markers.clear();
        map.mark(2, "frame");
        send();
        check(WHITE);
        assertTrue(events.isEmpty());
        map.markers.clear();
        map.mark(1, "frame");
        check(GREEN);
        assertEquals(1, events.size());
        map.tile(1, 63);
        send();
        game.accept(DungeonsTest.chat(SplitCues.START.examples().getFirst()));
        check(WHITE);
        game.readLines();
        assertEquals(List.of("All secrets found", "Room cleared"), lines);
    }

    @Test void temporaryLossKeepsHistoryButNewMapForgets() {
        send();
        check(GREEN);
        picture = null;
        game.ticks(5);
        check(63);
        check(WHITE);
        assertEquals(1, events.size());
        map.tile(1, 63);
        picture = new MapPicture(24, ++version, map.colors, map.markers);
        game.ticks(5);
        map.check(1, WHITE);
        picture = new MapPicture(24, ++version, map.colors, map.markers);
        game.ticks(5);
        game.readLines();
        assertEquals(List.of("All secrets found", "Room cleared"), lines);
    }

    private void bothChecks(String mode) {
        settings.set(DungeonMap.ROOM_DONE, mode);
        send();
        check(WHITE);
        check(GREEN);
        assertEquals(2, events.size());
    }

    @Test void offStillFiresRules() {
        settings.set(DungeonMap.ROOM_DONE_SOUND, "level_up");
        bothChecks("off");
        assertTrue(lines.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test void clearedOnly() {
        bothChecks("cleared");
        assertEquals(List.of("Room cleared"), lines);
    }

    @Test void secretsOnly() {
        bothChecks("secrets");
        assertEquals(List.of("All secrets found"), lines);
    }

    @Test void invalidSoundAndHiddenHudKeepBothLines() {
        settings.set(DungeonMap.ROOM_DONE_SOUND, "bad sound here !");
        settings.set(DungeonMap.HUD, false);
        bothChecks("both");
        assertTrue(values.get(DungeonMap.CARD).isEmpty());
        game.readLines();
        assertEquals(List.of("Room cleared", "All secrets found"), lines);
        assertTrue(game.alerts().isEmpty());
    }

    @Test void onlySecretsAreNewsByDefault() {
        assertEquals("secrets", DungeonMap.ROOM_DONE.defaultValue());
    }

    @Test void soundWithoutLine() {
        settings.set(DungeonMap.ROOM_DONE_LINE, false);
        settings.set(DungeonMap.ROOM_DONE_SOUND, "level_up");
        send();
        check(WHITE);
        assertTrue(lines.isEmpty());
        assertEquals(List.of("sound LEVEL_UP"), game.alerts());
    }

    @Test void disabledMap() {
        send();
        settings.set(Setting.toggle("dungeons.map.enabled", true), false);
        game.kernel().features().refresh();
        check(WHITE);
        assertTrue(lines.isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test void bossStopsNoticesEvenWithCardVisible() {
        settings.set(DungeonMap.HIDE_IN_BOSS, false);
        send();
        game.accept(DungeonsTest.chat(SplitCues.ENTRY.examples().getFirst()));
        check(GREEN);
        assertTrue(values.get(DungeonMap.CARD).isPresent());
        assertTrue(lines.isEmpty());
        assertTrue(events.isEmpty());
    }
}
