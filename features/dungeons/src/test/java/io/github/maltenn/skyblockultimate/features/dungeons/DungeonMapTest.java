package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class DungeonMapTest {
    private ReplayHarness game;
    private Values values;
    private final DungeonMap feature = new DungeonMap();
    private final MapFixtures f = new MapFixtures().tile(0, GREEN).tile(1, 63).mark(1, "frame");
    private MapPicture picture;
    private int watches;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var desc = module.features().stream().filter(it -> it.id().equals(Id.of("dungeons.map"))).findFirst().orElseThrow();
        var copy = new FeatureDescriptor(desc.id(), desc.scope(), desc.rating(), desc.enabledByDefault(),
                () -> feature, desc.settings());
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new ModuleDescriptor(module.id(), Set.of(), List.of(copy)));
        game.services().setDungeonMaps(new DungeonMaps() {
            @Override public boolean available() { return true; }
            @Override public Optional<MapPicture> latest() { return Optional.ofNullable(picture); }
            @Override public io.github.maltenn.skyblockultimate.api.event.Subscription watch() {
                watches++;
                return () -> watches--;
            }
        });
        values = game.kernel().services().get(Values.class);
        game.kernel().services().get(Triggers.class).listen(Id.of("dungeons.map_room_state"), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("dungeon");
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        game.ticks(6);
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    @Test void transitionsAndReactivation() {
        game.accept(DungeonsTest.chat(SplitCues.START.examples().getFirst()));
        picture = f.picture(1);
        game.ticks(100);
        assertEquals(1, feature.decodes);
        assertTrue(values.get(DungeonMap.CARD).isPresent());
        assertEquals(2L, values.get(DungeonMap.ROOMS).orElseThrow());
        assertEquals("normal", values.get(DungeonMap.ROOM).orElseThrow());
        assertTrue(values.get(DungeonMap.CLEARED).isEmpty());
        picture = f.check(1, WHITE).picture(2);
        game.ticks(10);
        assertEquals(List.of(Map.of("type", "normal", "state", "white", "tile", "1,0")), events);
        island("hub");
        assertTrue(values.get(DungeonMap.CARD).isEmpty());
        assertEquals(0, watches);
        island("dungeon");
        assertTrue(values.get(DungeonMap.CARD).isPresent());
        assertEquals(1L, values.get(DungeonMap.CLEARED).orElseThrow());
        assertEquals(1, events.size());
    }

    @Test void roomSignsFollowSafeColorsAtOnce() {
        picture = f.tile(2, 66).picture(1);
        game.ticks(100);
        int decodes = feature.decodes;
        assertFalse(values.get(DungeonMap.CARD).orElseThrow().toString().contains("#"));
        var safe = values.publish(Comfort.SAFE_COLORS);
        safe.set(true);
        game.ticks(5);
        assertTrue(values.get(DungeonMap.CARD).orElseThrow().toString().contains("#"));
        assertEquals(decodes, feature.decodes, "the map is not read again");
        safe.set(false);
        game.ticks(5);
        assertFalse(values.get(DungeonMap.CARD).orElseThrow().toString().contains("#"));
    }

    @Test void discoveredNamesRefreshWithoutDecodingOrRevealingUnopenedTiles() {
        picture = f.tile(2, 85).picture(1);
        game.ticks(5);
        try (var table = values.publish(DungeonRooms.TABLE)) {
            table.set(new DungeonRooms.Table(Map.of(1, "Altar Test", 2, "Hidden")));
            game.ticks(5);
            String card = values.get(DungeonMap.CARD).orElseThrow().toString();
            assertTrue(card.contains("Altar"));
            assertFalse(card.contains("Altar Test"));
            assertFalse(card.contains("Hidden"));
            table.clear(); // map_names off
            game.ticks(5);
            assertFalse(values.get(DungeonMap.CARD).orElseThrow().toString().contains("Altar"));
            assertEquals(1, feature.decodes);
        }
    }

    @Test void quiet() {
        assertTrue(values.get(DungeonMap.CARD).isEmpty());
        assertTrue(values.get(DungeonMap.ROOMS).isEmpty());
        picture = f.picture(1);
        game.ticks(5);
        assertTrue(values.get(DungeonMap.CARD).isPresent());
        game.accept(DungeonsTest.chat(SplitCues.ENTRY.examples().getFirst()));
        game.ticks(5);
        assertTrue(values.get(DungeonMap.CARD).isEmpty());
        assertEquals(0, watches);
        island("dynamic");
        assertTrue(values.get(DungeonMap.CARD).isEmpty());
        assertEquals(0, watches);
    }

    @Test void mergedCountsAndLostMap() {
        picture = f.fill(25, 5, 36, 16, 63).check(2, GREEN).tile(3, 66).check(3, RED)
                .tile(4, RED).tile(5, 85).mark(2, "player").picture(1);
        game.ticks(5);
        assertEquals(4L, values.get(DungeonMap.ROOMS).orElseThrow());
        assertEquals(1L, values.get(DungeonMap.GREEN).orElseThrow());
        assertEquals(1L, values.get(DungeonMap.CLEARED).orElseThrow());
        assertEquals(1L, values.get(DungeonMap.FAILED).orElseThrow());
        assertEquals(1L, values.get(DungeonMap.HIDDEN).orElseThrow());
        assertTrue(values.get(DungeonMap.MARKS_UNSURE).orElseThrow());
        assertTrue(values.get(DungeonMap.BLOOD_OPEN).orElseThrow());
        assertEquals("green", values.get(DungeonMap.ROOM_STATE).orElseThrow());
        assertTrue(events.isEmpty());
        picture = null;
        game.ticks(5);
        assertTrue(values.get(DungeonMap.CARD).isEmpty());
        assertTrue(values.get(DungeonMap.ROOMS).isEmpty());
        assertTrue(values.get(DungeonMap.MARKS_UNSURE).isEmpty());
        assertTrue(values.get(DungeonMap.BLOOD_OPEN).isEmpty());
    }

    @Test void theCardStaysInADoorway() {
        picture = f.picture(1);
        game.ticks(5);
        f.markers.clear();
        f.markers.add(new io.github.maltenn.skyblockultimate.api.world.MapMarker("frame", f.layout.left(1) - 2, f.layout.top(1) + 8, 0, Optional.empty()));
        picture = f.check(1, WHITE).picture(2);
        game.ticks(5);
        assertTrue(values.get(DungeonMap.CARD).isPresent());
        assertEquals(1L, values.get(DungeonMap.CLEARED).orElseThrow());
        assertEquals(1, events.size());
    }

    @Test void disableReleasesWatch() {
        picture = f.picture(1);
        game.ticks(5);
        assertEquals(1, watches);
        game.kernel().services().get(Settings.class).set(Setting.toggle("dungeons.map.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(5);
        assertEquals(0, watches);
        assertTrue(values.get(DungeonMap.CARD).isEmpty());
    }

    @Test void walkingReadsNoRoomsAgain() {
        picture = f.picture(1);
        game.ticks(5);
        var before = values.get(DungeonMap.CARD).orElseThrow();
        f.markers.clear();
        picture = f.mark(0, "frame").picture(2);
        game.ticks(5);
        assertEquals(1, feature.decodes);
        assertEquals("entrance", values.get(DungeonMap.ROOM).orElseThrow());
        assertNotEquals(before, values.get(DungeonMap.CARD).orElseThrow());
    }

    private void bar(String text) { game.accept(new Facts.Chat(GameText.of(text), true)); }

    private void time(int seconds) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
    }

    private String card() { return values.get(DungeonMap.CARD).map(Object::toString).orElse(""); }

    @Test void secretsOfARoomStayAfterLeavingItAndAfterARejoin() {
        time(100);
        picture = f.tile(2, 63).picture(1);
        game.ticks(5);
        assertFalse(card().contains("3/7"));
        bar("934/1086❤     3/7 Secrets     562/516✎ Mana");
        game.ticks(5);
        assertTrue(card().contains("3/7"));
        f.markers.clear();
        picture = f.mark(2, "frame").picture(2);
        game.ticks(5);
        bar("934/1086❤     0/2 Secrets     562/516✎ Mana");
        game.ticks(5);
        assertTrue(card().contains("3/7") && card().contains("0/2"));
        game.warp("hub1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.warp("mini1A", "dungeon", "Apple", "00000000-0000-0000-0000-000000000001");
        time(102);
        game.ticks(5);
        assertTrue(card().contains("3/7"), "the same run");
        time(5);
        game.ticks(5);
        assertFalse(card().contains("3/7"), "another run");
        game.kernel().services().get(Settings.class).set(DungeonMap.SECRETS, false);
        game.ticks(5);
        assertFalse(card().contains("0/2"));
    }

    @Test void theScoreMapIsNoDungeon() {
        game.kernel().services().get(Settings.class).set(DungeonMap.HIDE_IN_BOSS, false);
        picture = f.picture(1);
        game.ticks(5);
        assertFalse(card().isEmpty());
        picture = new MapFixtures().fill(0, 0, 128, 128, 63).picture(2);
        game.ticks(5);
        assertTrue(card().isEmpty());
        assertTrue(values.get(DungeonMap.ROOMS).isEmpty());
        assertTrue(values.get(MapCard.KEY).isEmpty());
    }

    @Test void namesOnlyWithALeapInHand() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, java.util.stream.Stream.of("Party (2)",
                "Me (Tank XL)", "Friend1 (Mage XL)", "", "Dungeon: Catacombs").map(GameText::of).toList()));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (F3)"),
                GameText.of("Time Elapsed: 1m 12s"), GameText.of("[M] Friend1 12k"))));
        game.ticks(20);
        picture = f.mark(0, "player").picture(1);
        game.ticks(5);
        assertTrue(card().contains("player:Friend1"));
        assertTrue(card().contains("text=Friend1") && card().contains("On the way"), "under the map: who does what");
        assertTrue(values.get(TeamJobs.SHOWN).orElse(false));
        game.kernel().services().get(Settings.class).set(DungeonMap.TEAM, false);
        game.ticks(5);
        assertTrue(values.get(TeamJobs.SHOWN).isEmpty());
        assertFalse(card().contains("text=Friend1"));
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ItemReader.read(Map.of("id", "SPIRIT_LEAP"), "Spirit Leap", List.of(), 1).orElseThrow());
        game.ticks(5);
        assertTrue(card().contains("text=Friend1"));
        game.kernel().services().get(Settings.class).set(DungeonMap.LEAP_NAMES, false);
        game.ticks(5);
        assertFalse(card().contains("text=Friend1"));
        assertEquals("Entrance ~30 m", values.get(MapCard.KEY).orElseThrow().where("Friend1"));
        held.close();
    }
}
