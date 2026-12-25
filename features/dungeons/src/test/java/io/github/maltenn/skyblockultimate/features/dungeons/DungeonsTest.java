package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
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
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now,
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
    void scoreFormula() {
        // Full rooms and secrets on F7, 5 crypts, nothing failed, fast, before special bonuses.
        var run = new DungeonScore.Run("F7", 600, 100, 30, 0, 100, 60, 5, 0, 0, 0, 0);
        assertEquals(new DungeonScore(100, 100, 100, 5), DungeonScore.of(run));
        assertEquals("S+", DungeonScore.rank(305));
        // F5 needs 70 % of the secrets: 35 % gives half the secret points.
        var f5 = new DungeonScore.Run("F5", 300, 50, 10, 0, 35, 14, 1, 2, 1, 0, 0);
        assertEquals(new DungeonScore(20 + 40 - 10 - 4, 30 + 20, 100, 1), DungeonScore.of(f5));
        // Speed drops after the allowance plus 8 minutes.
        assertEquals(100, DungeonScore.speed("F7", 360 + 479));
        assertEquals(90, DungeonScore.speed("F7", 360 + 600));
        assertEquals(0, DungeonScore.speed("F1", 120 + 4000));
        // 40 secrets are 50 %, so there are 80; F7 needs all of them.
        assertEquals(40, DungeonScore.secretsNeeded(new DungeonScore.Run("F7", 0, 0, 0, 2, 50, 40, 0, 0, 0, 0, 0)));
        assertEquals(480 + 360 - 300, DungeonScore.fullSpeedLeft("F7", 300));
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
        // 18 rooms are 60 %, so there are 30; Blood and the boss are counted ahead: 20 of 30.
        // skill 20 + 53 - 10 - 2 = 61, rooms 40 + secrets 20, speed 100, bonus 2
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

    @Test
    void paulsPerkAddsTenPoints() {
        harness.accept(sidebar("05m 12s", "60% (180)"));
        harness.accept(tab("50", 30, 2, 1, "Water Board: [✔]", "Three Weirdos: [✦]"));
        harness.ticks(10);
        assertEquals(Optional.of(223L), values.get(DungeonRun.SCORE));
        var now = harness.kernel().services().get(java.time.InstantSource.class).instant();
        var ezpz = new Election.Perk("EZPZ", "");
        for (boolean minister : List.of(false, true)) {
            harness.election(Optional.of(new Election.Snapshot("Mayor", "key", minister ? List.of() : List.of(ezpz),
                    minister ? Optional.of(new Election.Minister("Paul", ezpz)) : Optional.empty(),
                    Election.Term.at(now).year(), now, List.of(), false)));
            harness.ticks(10);
            assertEquals(Optional.of(233L), values.get(DungeonRun.SCORE));
        }
        harness.election(Optional.empty());
        values.publish(io.github.maltenn.skyblockultimate.api.value.ValueKey.of("mayor.perk.ezpz.active", Boolean.class))
                .set(true);
        harness.ticks(10);
        assertEquals(Optional.of(233L), values.get(DungeonRun.SCORE), "Jerry can borrow it");
    }

    @Test
    void aFailedPuzzleRoomIsNotCountedTwice() {
        // 36 rooms, one puzzle failed and its room left open: the wiki's 14 points in all.
        var run = new DungeonScore.Run("F7", 600, 35 * 100 / 36.0, 35, 0, 100, 60, 5, 0, 1, 0, 0);
        assertEquals(305 - 14, DungeonScore.of(run).total(), 1);
    }

    @Test
    void theEntranceGivesSeventyPercentAndTwentyMinutes() {
        var run = new DungeonScore.Run("E", 1199, 100, 10, 0, 100, 20, 0, 0, 0, 0, 0);
        assertEquals(210, DungeonScore.of(run).total());
        assertEquals(1, DungeonScore.fullSpeedLeft("E", 1199));
        assertTrue(DungeonScore.speed("E", 1260) < 100);
    }

    @Test
    void bonusPointsSaveSecrets() {
        // 60 secrets on F7. Crypts and the Mimic give 7 points, so 33 of 40 secret points do.
        assertEquals(50 - 30, DungeonScore.secretsNeeded(f7(30, 5, 0, 0, 1, 2)));
        // A death costs two points, a failed puzzle ten: S+ is gone, so the full points are the goal.
        assertEquals(53 - 30, DungeonScore.secretsNeeded(f7(30, 5, 1, 0, 0, 2)));
        assertEquals(60 - 30, DungeonScore.secretsNeeded(f7(30, 5, 0, 1, 0, 2)));
        // Paul's ten points.
        assertEquals(35 - 30, DungeonScore.secretsNeeded(f7(30, 5, 0, 0, 0, 12)));
        assertEquals(0, DungeonScore.secretsNeeded(f7(55, 5, 0, 0, 0, 2)));
    }

    /** The Next card and the roles follow the player's own score to aim for, not S+. */
    @Test
    void secretsFollowTheChosenScore() {
        assertEquals(0, DungeonScore.secretsNeeded(f7(55, 5, 0, 0, 0, 2), 300));
        assertEquals(60 - 55, DungeonScore.secretsNeeded(f7(55, 5, 0, 0, 0, 2), 307));
        assertEquals(60 - 55, DungeonScore.secretsNeeded(f7(55, 5, 0, 0, 0, 2), 317));
        assertEquals(0, DungeonScore.secretsNeeded(f7(30, 5, 0, 0, 0, 2), 270));

        harness.accept(sidebar("05m 12s", "60% (180)"));
        harness.accept(tab("50", 30, 5, 0, "Water Board: [✔]"));
        harness.ticks(10);
        assertEquals(values.get(DungeonRun.SECRETS_NEEDED), values.get(DungeonRun.TARGET_SECRETS));
        harness.kernel().services().get(Settings.class).set(DungeonCopilot.TARGET_SCORE, 270L);
        harness.ticks(10);
        assertEquals(Optional.of(0L), values.get(DungeonRun.TARGET_SECRETS));
        assertTrue(values.get(DungeonRun.SECRETS_NEEDED).orElseThrow() > 0);
    }

    /** 14 points less, not 10, for a failed puzzle: its room never counts. */
    @Test
    void theRoomOfAFailedPuzzleStaysOpen() {
        assertEquals(DungeonScore.secretsNeeded(f7(20, 5, 0, 0, 0, 2), 300 + 15), DungeonScore.secretsNeeded(f7(20, 5, 0, 1, 0, 2), 300));
        assertTrue(DungeonScore.roomsReach(f7(60, 5, 0, 0, 1, 2), 300), "an open puzzle can be solved");
        assertTrue(DungeonScore.roomsReach(f7(60, 5, 3, 0, 0, 2), 300));
        assertTrue(!DungeonScore.roomsReach(f7(60, 5, 6, 0, 0, 2), 300), "twelve points for deaths, seven to spare");
        assertTrue(!DungeonScore.roomsReach(f7(59, 5, 0, 0, 0, 2), 307));
    }

    private static DungeonScore.Run f7(int found, int crypts, int deaths, int failed, int open, int special) {
        return new DungeonScore.Run("F7", 300, 50, 15, 2, found * 100 / 60.0, found, crypts, deaths, failed, open,
                special);
    }

    @Test
    void theBloodRoomCountsOnceAndPaulAddsTen() {
        harness.accept(sidebar("05m 12s", "60% (180)"));
        harness.accept(tab("50", 30, 0, 0));
        harness.ticks(10);
        long before = values.get(DungeonRun.SCORE).orElseThrow();
        harness.accept(chat("[BOSS] The Watcher: You have proven yourself. You may pass."));
        harness.ticks(10);
        assertEquals(before, values.get(DungeonRun.SCORE).orElseThrow(), "the tab list is a few seconds behind");
        now = now.plusSeconds(6);
        harness.ticks(10);
        // One room of 30: 2 exploration and 2 to 3 skill points.
        assertEquals(before - 5, values.get(DungeonRun.SCORE).orElseThrow());
        var paul = values.publish(ValueKey.of("mayor.perk.ezpz.active", Boolean.class));
        paul.set(true);
        harness.ticks(10);
        assertEquals(before + 5, values.get(DungeonRun.SCORE).orElseThrow());
        paul.close();
    }

    @Test
    void calloutsForKeysBloodAndPuzzles() {
        List<Map<String, Object>> keys = new ArrayList<>();
        List<String> lines = Lines.of(harness);
        harness.services().triggers().listen(Id.of("dungeon.key"), keys::add);
        harness.accept(chat("[MVP+] Player1 has obtained Wither Key!"));
        harness.accept(chat("[BOSS] The Watcher: That will be enough for now."));
        harness.accept(chat("PUZZLE FAIL! Player2 killed a Blaze in the wrong order! Yikes!"));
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
        assertTrue(harness.alerts().contains("chat [SBU] New best on F7: 6:30"));
        assertEquals(Optional.of(2L), values.get(DungeonStats.RUNS));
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
            assertEquals("6:05", DungeonRun.clock(365));
        } finally {
            java.util.Locale.setDefault(before);
        }
    }
}
