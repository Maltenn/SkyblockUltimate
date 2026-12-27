package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.dungeons.DungeonScore.Loss;
import io.github.maltenn.skyblockultimate.features.dungeons.DungeonScore.Run;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Every floor's limits, and the borders of each part. Rules: docs/dungeons.md, "Live score". */
class DungeonScoreTest {
    private static Run run(String floor, long seconds, double secrets, int crypts, int deaths, int failed, int bonus) {
        return new Run(floor, seconds, 100, 36, 0, secrets, (int) Math.round(secrets), crypts, deaths, failed, 0, bonus);
    }

    @Test
    void aCleanFastRunIsFullPointsOnEveryFloor() {
        var share = Map.ofEntries(Map.entry("F1", 30), Map.entry("F2", 40), Map.entry("F3", 50), Map.entry("F4", 60),
                Map.entry("F5", 70), Map.entry("F6", 85), Map.entry("F7", 100), Map.entry("M1", 100), Map.entry("M2", 100),
                Map.entry("M3", 100), Map.entry("M4", 100), Map.entry("M5", 100), Map.entry("M6", 100), Map.entry("M7", 100));
        share.forEach((floor, percent) -> {
            assertEquals(300, DungeonScore.of(run(floor, 60, percent, 0, 0, 0, 0)).total(), floor);
            int lower = DungeonScore.of(run(floor, 60, percent - 0.1, 0, 0, 0, 0)).total();
            assertEquals(299, lower, floor + " just below its share");
        });
        assertEquals("S+", DungeonScore.rank(300));
        assertEquals("S", DungeonScore.rank(299));
    }

    @Test
    void speedHoldsUntilTheFloorsTimeLimit() {
        var limits = Map.ofEntries(Map.entry("E", 20), Map.entry("F1", 10), Map.entry("F2", 10), Map.entry("F3", 10),
                Map.entry("F4", 12), Map.entry("F5", 10), Map.entry("F6", 12), Map.entry("F7", 14), Map.entry("M1", 8),
                Map.entry("M2", 8), Map.entry("M3", 8), Map.entry("M4", 8), Map.entry("M5", 8), Map.entry("M6", 10),
                Map.entry("M7", 14));
        limits.forEach((floor, minutes) -> {
            long end = minutes * 60;
            assertEquals(0, DungeonScore.fullSpeedLeft(floor, end), floor);
            assertEquals(1, DungeonScore.fullSpeedLeft(floor, end - 1), floor);
            assertEquals(100, DungeonScore.speed(floor, end), floor);
            assertEquals(99, DungeonScore.speed(floor, end + 12), floor);
            assertEquals(90, DungeonScore.speed(floor, end + 120), floor);
            assertEquals(80, DungeonScore.speed(floor, end + 360), floor);
            assertEquals(70, DungeonScore.speed(floor, end + 660), floor);
        });
        assertEquals(0, DungeonScore.speed("F1", 120 + 3940));
        int last = 100;
        for (long s = 0; s < 6000; s++) {
            int now = DungeonScore.speed("F7", s);
            assertTrue(now <= last && now >= 0 && last - now <= 1, "at " + s);
            last = now;
        }
    }

    @Test
    void roomsCountForSkillAndExploration() {
        // Half the rooms: skill 20 + 40, exploration 30 + 40.
        var half = new Run("F7", 60, 50, 18, 0, 100, 60, 0, 0, 0, 0, 0);
        assertEquals(new DungeonScore(60, 70, 100, 0), DungeonScore.of(half));
        // Blood and the boss still come: 20 of 36.
        var pending = new Run("F7", 60, 50, 18, 2, 100, 60, 0, 0, 0, 0, 0);
        assertEquals(new DungeonScore(20 + 44, 33 + 40, 100, 0), DungeonScore.of(pending));
        // The last two rooms are the ones to come: full points.
        assertEquals(300, DungeonScore.of(new Run("F7", 60, 94, 34, 2, 100, 60, 0, 0, 0, 0, 0)).total());
        // Without the count of rooms the share alone has to do.
        assertEquals(60, DungeonScore.of(new Run("F7", 60, 50, 0, 2, 100, 60, 0, 0, 0, 0, 0)).skill());
        assertEquals(20, DungeonScore.of(new Run("F7", 0, 0, 0, 2, 0, 0, 0, 0, 0, 2, 0)).skill());
    }

    @Test
    void deathsPuzzlesAndBonus() {
        assertEquals(98, DungeonScore.of(run("F7", 60, 100, 0, 1, 0, 0)).skill());
        assertEquals(88, DungeonScore.of(run("F7", 60, 100, 0, 1, 1, 0)).skill());
        assertEquals(20, DungeonScore.of(run("F7", 60, 100, 0, 30, 2, 0)).skill(), "never below 20");
        assertEquals(5, DungeonScore.of(run("F7", 60, 100, 9, 0, 0, 0)).bonus(), "five crypts at most");
        // Three deaths with five crypts and the Mimic still make S+ on F7, four do not.
        assertEquals("S+", DungeonScore.rank(DungeonScore.of(run("F7", 60, 100, 5, 3, 0, 2)).total()));
        assertEquals("S", DungeonScore.rank(DungeonScore.of(run("F7", 60, 100, 5, 4, 0, 2)).total()));
        assertEquals("S+", DungeonScore.rank(DungeonScore.of(run("F7", 60, 100, 5, 8, 0, 2 + DungeonScore.EZPZ)).total()));
    }

    @Test
    void theEntranceIsScaled() {
        assertEquals(new DungeonScore(70, 70, 70, 4), DungeonScore.of(run("E", 60, 30, 5, 0, 0, 0)));
    }

    @Test
    void secretsForSPlus() {
        // 60 secrets on F7. Nothing else yet: all of them.
        assertEquals(30, DungeonScore.secretsNeeded(new Run("F7", 60, 50, 18, 2, 50, 30, 0, 0, 0, 2, 0)));
        // Five crypts and the Mimic give 7: 33 of 40 points, 49.5 secrets.
        assertEquals(20, DungeonScore.secretsNeeded(new Run("F7", 60, 50, 18, 2, 50, 30, 5, 0, 0, 0, 2)));
        // Two deaths take 4 back.
        assertEquals(26, DungeonScore.secretsNeeded(new Run("F7", 60, 50, 18, 2, 50, 30, 5, 2, 0, 0, 2)));
        // EZPZ: 23 of 40 points, 34.5 secrets.
        assertEquals(5, DungeonScore.secretsNeeded(new Run("F7", 60, 50, 18, 2, 50, 30, 5, 0, 0, 0, 12)));
        // A failed puzzle and its room are lost: S+ is out of reach without more bonus, all secrets count.
        assertEquals(30, DungeonScore.secretsNeeded(new Run("F7", 60, 50, 18, 2, 50, 30, 5, 0, 1, 0, 2)));
        // F1 asks for 30 %: of 20 secrets that is 6.
        assertEquals(1, DungeonScore.secretsNeeded(new Run("F1", 60, 50, 8, 2, 25, 5, 0, 0, 0, 0, 0)));
        assertEquals(-1, DungeonScore.secretsNeeded(new Run("F7", 60, 50, 18, 2, 0, 0, 0, 0, 0, 0, 0)));
        // As many as it says do make S+.
        for (int crypts = 0; crypts <= 5; crypts++) {
            for (int deaths = 0; deaths < 3; deaths++) {
                int needed = DungeonScore.secretsNeeded(new Run("F6", 60, 50, 18, 2, 50, 30, crypts, deaths, 0, 1, 2));
                int found = 30 + needed;
                int total = DungeonScore.of(new Run("F6", 60, 100, 36, 0, found / 0.6, found, crypts, deaths, 0, 0, 2)).total();
                if (needed < 21) assertTrue(total >= 300, crypts + " crypts, " + deaths + " deaths: " + total);
            }
        }
    }

    @Test
    void lossesNameWhatWasMissing() {
        assertEquals(List.of(), DungeonScore.losses(run("F7", 60, 100, 5, 0, 0, 0)));
        assertEquals(List.of(new Loss("secrets", 20), new Loss("puzzles", 10), new Loss("deaths", 4), new Loss("crypts", 2)),
                DungeonScore.losses(run("F7", 60, 50, 3, 2, 1, 0)));
    }

    @Test
    void aRoomJustFinishedWaitsForItsCount() {
        var blood = new ScoreReading.Counted();
        assertEquals(1, blood.pending(100, 10));
        blood.finish(100, 10);
        assertEquals(1, blood.pending(102, 10));
        assertEquals(0, blood.pending(103, 11));
        assertEquals(0, blood.pending(104, 11));
        var late = new ScoreReading.Counted();
        late.finish(100, 10);
        assertEquals(0, late.pending(106, 10));
    }
}
