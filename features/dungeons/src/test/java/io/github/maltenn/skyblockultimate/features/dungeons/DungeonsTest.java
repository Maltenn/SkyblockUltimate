package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The dungeon module through the real wiring, with sidebar, tab and chat text as the wiki describes it. */
class DungeonsTest {
    @TempDir
    Path folder;

    private ReplayHarness harness;
    private Values values;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"),
                modules.toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    private static Facts.Scoreboard sidebar(String time, String cleared) {
        List<GameText> lines = Stream.of("12/14/26 m77CK", " ⏣ The Catacombs (F7)", "", "Time Elapsed: " + time,
                "Cleared: " + cleared, "", "[M] Player1 1,234❤").map(GameText::of).toList();
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines);
    }

    static Facts.TabList tab(String secretsPct, int secrets, int crypts, int deaths, String... puzzles) {
        List<String> entries = new ArrayList<>(List.of("         Party (2)", "[MVP+] Player1 (Mage L)",
                "[VIP] Player2 (Tank XL)", "", "Dungeon: Catacombs", "Opened Rooms: 20", "Completed Rooms: 18",
                "Secrets Found: " + secrets, "Time: 05m 12s", "", "Puzzles: (" + puzzles.length + ")"));
        entries.addAll(List.of(puzzles));
        entries.addAll(List.of("", "Team Deaths: " + deaths, "Secrets Found: " + secretsPct + "%",
                "Crypts: " + crypts));
        return new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList());
    }

    static Facts.Chat chat(String text) {
        return new Facts.Chat(GameText.of(text), false);
    }

    @Test
    void readsTheRunAndAlertsOnceAtSPlus() {
        harness.accept(sidebar("05m 12s", "60% (180)"));
        harness.accept(tab("50", 30, 2, 1, "Water Board: [✔]", "Three Weirdos: [✦]"));
        harness.ticks(10);
        assertEquals(Optional.of("F7"), values.get(DungeonRun.FLOOR));
        assertEquals(Optional.of(312L), values.get(DungeonRun.SECONDS));
        assertEquals(Optional.of(30L), values.get(DungeonRun.SECRETS_NEEDED));
        assertEquals(Optional.of(2L), values.get(DungeonRun.CRYPTS));
        assertEquals(Optional.of("1/2"), values.get(DungeonRun.PUZZLES));
        // 18 rooms are 60 %, so there are 30; Blood and the boss still come: 20 of 30.
        // skill 20 + 53 - 10 - 2, rooms 40 + secrets 20, speed 100, bonus 2
        assertEquals(Optional.of(223L), values.get(DungeonRun.SCORE));
        assertEquals(Optional.of("B"), values.get(DungeonRun.RANK));
        assertTrue(harness.alerts().isEmpty());

        harness.accept(sidebar("09m 40s", "100% (300)"));
        harness.accept(tab("100", 60, 5, 0, "Water Board: [✔]", "Three Weirdos: [✔]"));
        harness.ticks(10);
        assertEquals(Optional.of(307L), values.get(DungeonRun.SCORE));
        assertEquals(List.of("title 300 score · S+ reached", "sound PING"), harness.alerts());
        harness.ticks(30);
        assertEquals(2, harness.alerts().size(), "the S+ alert comes once");
    }

    /** Skyblocker DungeonScore.java and Odin DungeonUtils.kt give the skill part room by room. */
    @Test
    void halfAClearedMapIsNoSRank() {
        List<String> lines = Lines.of(harness);
        harness.accept(sidebar("03m 00s", "50% (190)"));
        harness.accept(tab("100", 40, 5, 0, "Water Board: [✔]"));
        harness.ticks(10);
        // 20 of 36 rooms with Blood and the boss: skill 20+44, rooms 33 + secrets 40, speed 100, bonus 5, Mimic 2.
        assertEquals(Optional.of(244L), values.get(DungeonRun.SCORE));
        assertFalse(lines.contains("Score 270: S reached"), lines.toString());
        // Blood is done: once the tab list had time to count its room, it counts there only, never twice.
        harness.accept(chat("[BOSS] The Watcher: You have proven yourself. You may pass."));
        harness.ticks(10);
        assertEquals(Optional.of(244L), values.get(DungeonRun.SCORE));
        harness.accept(sidebar("03m 07s", "50% (190)"));
        harness.ticks(10);
        assertEquals(Optional.of(240L), values.get(DungeonRun.SCORE));
    }

    @Test
    void calloutsForKeysBloodAndPuzzles() {
        List<Map<String, Object>> keys = new ArrayList<>();
        List<String> lines = Lines.of(harness);
        harness.services().triggers().listen(Id.of("dungeon.key"), keys::add);
        harness.kernel().services().get(Settings.class).set(DungeonCallouts.KEYS, true);
        harness.kernel().services().get(Settings.class).set(DungeonCallouts.BLOOD, true);
        harness.accept(chat("[MVP+] Player1 has obtained Wither Key!"));
        harness.accept(chat("[BOSS] The Watcher: That will be enough for now."));
        harness.accept(chat("PUZZLE FAIL! Player2 killed a Blaze in the wrong order! Yikes!"));
        harness.ticks(1);
        assertEquals("Wither", keys.get(0).get("key"));
        assertEquals("Player1", keys.get(0).get("player"));
        assertEquals(List.of("Wither Key picked up", "Blood spawned", "Puzzle failed"), lines);
        harness.accept(chat(" ☠ Player1 was killed by Crypt Lurker and became a ghost."));
        assertEquals(List.of(), harness.alerts(), "chat already says it");
        harness.kernel().services().get(Settings.class).set(DungeonCallouts.DEATHS, true);
        harness.accept(chat(" ☠ Player2 was killed by Crypt Lurker and became a ghost."));
        assertEquals(List.of("sound WARNING"), harness.alerts());
    }

    @Test
    void keepsThePersonalBestPerFloor() {
        Settings settings = harness.kernel().services().get(Settings.class);
        harness.accept(sidebar("07m 00s", "100% (300)"));
        harness.ticks(10);
        harness.accept(chat("                         Team Score: 300 (S+)"));
        assertEquals(420L, settings.get(DungeonStats.best("F7")));
        assertEquals(Optional.of(300L), values.get(DungeonStats.LAST_SCORE));
        assertTrue(harness.alerts().stream().noneMatch(a -> a.contains("New best")), "the first run sets, no note");

        harness.accept(sidebar("06m 30s", "100% (300)"));
        harness.ticks(10);
        harness.accept(chat("Team Score: 287 (S)"));
        assertEquals(390L, settings.get(DungeonStats.best("F7")));
        assertTrue(harness.alerts().contains("sound LEVEL_UP"));
        assertFalse(harness.alerts().contains("chat [SBU] New best on F7: 6m 30s"), "the run card says it");
        settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("dungeons.score.enabled", true), false);
        harness.kernel().features().refresh();
        harness.accept(sidebar("06m 00s", "100% (300)"));
        harness.ticks(10);
        harness.accept(chat("Team Score: 287 (S)"));
        assertTrue(harness.alerts().contains("chat [SBU] New best on F7: 6m"));
        assertEquals(Optional.of(3L), values.get(DungeonStats.RUNS));
    }

    @Test
    void theBestIsSaidInChatWhileTheRunCardDoesNotRun(@TempDir Path other) {
        var module = new GeneratedModule().modules().getFirst();
        harness = ReplayHarness.withServices(other, (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"),
                new ModuleDescriptor(module.id(), module.dependsOn(),
                        module.features().stream().filter(f -> f.id().value().equals("dungeons.stats")).toList()));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        for (String time : List.of("07m 00s", "06m 30s")) {
            harness.accept(sidebar(time, "100% (300)"));
            harness.ticks(10);
            harness.accept(chat("Team Score: 300 (S+)"));
        }
        assertTrue(harness.alerts().contains("chat [SBU] New best on F7: 6m 30s"), harness.alerts().toString());
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void failedRunIsNoPersonalBest() {
        Settings settings = harness.kernel().services().get(Settings.class);
        harness.accept(sidebar("02m 00s", "30% (90)"));
        harness.ticks(10);
        harness.accept(chat("Team Score: 104 (C)"));
        assertEquals(0L, settings.get(DungeonStats.best("F7")));
        assertEquals(Optional.of(104L), values.get(DungeonStats.LAST_SCORE));
        harness.accept(chat(" ☠ Defeated Necron in 2m 0s"));
        assertEquals(120L, settings.get(DungeonStats.best("F7")), "the defeat line can follow the score");
        harness.accept(sidebar("01m 50s", "30% (90)"));
        harness.ticks(10);
        harness.accept(chat(" ☠ Defeated Necron in 1m 50s"));
        harness.accept(chat("Team Score: 200 (B)"));
        assertEquals(110L, settings.get(DungeonStats.best("F7")));
    }

    @Test
    void onlyAWonRunFiresBossDefeated() {
        var finished = new java.util.ArrayList<Map<String, Object>>();
        var defeated = new java.util.ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(io.github.maltenn.skyblockultimate.api.Id.of("dungeon.run_finished"), finished::add);
        harness.services().triggers().listen(io.github.maltenn.skyblockultimate.api.Id.of("dungeon.boss_defeated"), defeated::add);
        harness.accept(sidebar("02m 00s", "30% (90)"));
        harness.ticks(10);
        harness.accept(chat("Team Score: 104 (C)"));
        assertEquals(1, finished.size());
        assertEquals(0, defeated.size());
        harness.accept(chat(" ☠ Defeated Necron in 2m 0s"));
        assertEquals(java.util.List.of(Map.of("floor", "F7")), defeated, "the defeat line can follow the score");
        harness.accept(chat("Team Score: 300 (S+)"));
        harness.accept(chat(" ☠ Defeated Necron in 2m 0s"));
        assertEquals(2, defeated.size(), "once per run");
    }

    @Test
    void clockUsesPlainDigitsInEveryLanguage() {
        var before = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ar-EG-u-nu-arab"));
            assertEquals("6m 5s", DungeonRun.clock(365));
        } finally {
            java.util.Locale.setDefault(before);
        }
    }
}
