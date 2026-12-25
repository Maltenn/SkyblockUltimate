package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SplitsTest {
    @TempDir Path folder;
    private ReplayHarness replay;
    private Values values;
    private Tracker tracker;
    private long now;
    private String floor;
    private final List<Map<String, Object>> splits = new ArrayList<>();
    private final List<Map<String, Object>> pbs = new ArrayList<>();

    @BeforeEach
    void setup() {
        replay = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = replay.kernel().services().get(Values.class);
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        tracker = replay.services().trackers().tracker(Id.of("dungeons.splits"));
        replay.services().triggers().listen(Id.of("dungeon.split"), splits::add);
        replay.services().triggers().listen(Id.of("dungeon.split_pb"), pbs::add);
    }

    private void sidebar(int seconds) {
        replay.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: " + seconds + "s"))));
        replay.ticks(10);
    }

    @AfterEach
    void noFeatureErrors() {
        assertTrue(replay.errors().isEmpty(), replay.errors().toString());
    }

    @Test
    void onlyResyncOutsideTwoSecondsAndKeepFractionalTime() {
        begin("F4");
        now += 7750;
        sidebar(10);
        replay.ticks(2);
        assertEquals(8.0, values.get(DungeonSplits.SECONDS).orElseThrow());
        sidebar(11);
        now += 123;
        replay.ticks(2);
        assertEquals(11.123, values.get(DungeonSplits.SECONDS).orElseThrow());
        assertNotNull(values.get(SplitHud.TABLE).orElseThrow().card(false));
    }

    @Test
    void missingBloodClearDoesNotCreateCombinedBest() {
        begin("M5");
        cue(10, "The BLOOD DOOR has been opened!");
        chat("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
        assertEquals(1, splits.size());
        cue(30, "[BOSS] Livid: Welcome, you've arrived right on time...");
        assertTrue(pbs.isEmpty());
        cue(40, " ☠ Defeated Livid in 40s");
        var records = new SplitRecords(tracker, "M5", 4);
        assertEquals(0, records.sum());
        assertArrayEquals(new long[]{10250, 0, 0, 10000}, records.segments);
        assertArrayEquals(new long[]{10250, 0, 30000, 40000}, records.cumulative);
        assertFalse(replay.alerts().contains("sound WARNING"));
    }

    private void chat(String text) {
        replay.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void begin(String f) {
        floor = f;
        sidebar(0);
        chat("[NPC] Mort: Here, I found this map when I first entered the dungeon.");
        now += 250;
        chat("[NPC] Mort: Right-click the Orb for spells, and Left-click (or Drop) to use your Ultimate!");
        assertEquals("Blood open", values.get(DungeonSplits.SPLIT).orElseThrow());
    }

    private void cue(int seconds, String text) {
        now += 10000;
        sidebar(seconds);
        chat(text);
    }

    private void boss(String f) {
        begin(f);
        cue(10, "The BLOOD DOOR has been opened!");
        chat("[BOSS] The Watcher: Ah, we meet again...");
        cue(20, "[BOSS] The Watcher: You have proven yourself. You may pass.");
        cue(30, SplitCues.ENTRY.examples().get(f.charAt(1) - '1'));
    }

    @Test
    void seventhFloors() {
        for (String f : List.of("F7", "M7")) {
            splits.clear();
            boss(f);
            cue(40, "[BOSS] Storm: Pathetic Maxor, just like expected.");
            cue(50, "[BOSS] Goldor: Who dares trespass into my domain?");
            cue(60, "The Core entrance is opening!");
            cue(70, "[BOSS] Necron: You went further than any human before, congratulations.");
            assertEquals(40.0, values.get(DungeonSplits.BOSS).orElseThrow());
            if (f.equals("M7")) {
                cue(80, "[BOSS] Necron: All this, for nothing...");
                assertEquals("Dragons", values.get(DungeonSplits.SPLIT).orElseThrow());
                cue(90, " ☠ Defeated Wither King in 1m 30s");
            } else {
                cue(80, " ☠ Defeated Necron in 1m 20s");
            }
            assertEquals(f.equals("F7") ? 8 : 9, splits.size());
            assertEquals(10.25, splits.getFirst().get("segment"));
            assertEquals(9.75, splits.getLast().get("segment"));
            assertEquals(10.0 * splits.size(), splits.getLast().get("cumulative"));
            assertTrue(values.get(DungeonSplits.SPLIT).isEmpty());
        }
        assertEquals(17, pbs.size());
    }

    @Test
    void earlyFloors() {
        for (String f : List.of("F1", "F2", "F3", "F6")) {
            boss(f);
            switch (f) {
                case "F1" -> cue(40, "[BOSS] Bonzo: Oh I'm dead!");
                case "F2" -> cue(40, "[BOSS] Scarf: Did you forget? I was taught by the best! Let's dance.");
                case "F3" -> {
                    cue(40, "[BOSS] The Professor: Oh? You found my Guardians' one weakness?");
                    cue(50, "[BOSS] The Professor: ...I see. You have forced me to use my ultimate technique.");
                }
                case "F6" -> {
                    cue(40, "[BOSS] Sadan: ENOUGH!");
                    cue(50, "[BOSS] Sadan: You did it. I understand now, you have earned my respect.");
                }
            }
            cue(60, " ☠ Defeated Boss in 1m 0s");
            assertTrue(new SplitRecords(tracker, f, SplitCues.route(f).size()).sum() > 0);
        }
    }

    @Test
    void failedRunAndLeavingDiscardBests() {
        boss("F7");
        chat("Team Score: 100 (D)");
        chat(" ☠ Defeated Necron in 30s");
        boss("F7");
        replay.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        assertTrue(pbs.isEmpty());
        assertTrue(tracker.label("F7.segments").isEmpty());
        assertTrue(values.get(DungeonSplits.SPLIT).isEmpty());
    }

    private void entrance(int open, int end) {
        begin("E");
        cue(open, "[BOSS] The Watcher: Ah, we meet again...");
        cue(end, " ☠ Defeated The Watcher in " + end + "s");
    }

    @Test
    void resyncSeparateBestsHistoryAndProfiles() {
        replay.services().trackers().setProfile(Optional.of("apple"));
        entrance(20, 30);
        assertEquals(20.0, splits.getFirst().get("segment"));
        entrance(5, 25);
        SplitRecords records = new SplitRecords(tracker, "E", 2);
        assertArrayEquals(new long[]{5000, 10000}, records.segments);
        assertArrayEquals(new long[]{5000, 25000}, records.cumulative);
        assertEquals(15000, records.sum());
        for (int i = 0; i < 10; i++) {
            begin("E");
            assertEquals(15.0, values.get(DungeonSplits.SUM).orElseThrow());
            cue(15, "The BLOOD DOOR has been opened!");
            assertEquals(-10.0, values.get(DungeonSplits.DELTA).orElseThrow());
            cue(40 + i, " ☠ Defeated The Watcher in 40s");
        }
        var history = tracker.label("E.history").orElseThrow().lines().toList();
        assertEquals(10, history.size());
        assertEquals("15000,49000", history.getFirst());
        replay.services().trackers().setProfile(Optional.of("pear"));
        assertTrue(tracker.label("E.history").isEmpty());
        entrance(30, 50);
        replay.services().trackers().setProfile(Optional.of("apple"));
        assertEquals(15000, new SplitRecords(tracker, "E", 2).sum());
    }

    @Test
    void scoreBeforeTheDefeatLineKeepsTheRun() {
        begin("E");
        cue(10, "[BOSS] The Watcher: Ah, we meet again...");
        now += 10000;
        sidebar(20);
        chat("Team Score: 287 (S)");
        chat(" ☠ Defeated The Watcher in 20s");
        assertArrayEquals(new long[]{10250, 20000}, new SplitRecords(tracker, "E", 2).cumulative);
        begin("E");
        cue(5, "[BOSS] The Watcher: Ah, we meet again...");
        cue(8, "Team Score: 100 (D)");
        replay.ticks(21);
        assertTrue(values.get(DungeonSplits.SPLIT).isEmpty());
        chat(" ☠ Defeated The Watcher in 8s");
        assertArrayEquals(new long[]{10250, 20000}, new SplitRecords(tracker, "E", 2).cumulative);
    }
}
