package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.features.combat.FightClock.Fight;
import io.github.maltenn.skyblockultimate.features.combat.FightRecords.Kind;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FightRecordsTest {
    private static final Tier IV = new Tier(SlayerLevels.ZOMBIE, 4);

    private FightRecords records(Path folder) {
        var harness = ReplayHarness.withServices(folder, InstantSource.system());
        return new FightRecords(harness.kernel().services().get(Trackers.class).tracker(Id.of("slayer_best")));
    }

    @Test
    void cleanOnlyAndSeparateByLineAndTier(@TempDir Path folder) {
        var book = records(folder);
        assertEquals(Kind.FIRST, book.record(new Fight(IV, 1200, true), 10).kind());
        var record = book.record(new Fight(IV, 1000, true), 20);
        assertEquals(Kind.RECORD, record.kind());
        assertEquals(new FightRecords.Best(1200, 10), record.previous().orElseThrow());
        var slower = book.record(new Fight(IV, 1300, true), 30);
        assertEquals(Kind.SLOWER, slower.kind());
        assertEquals(300, slower.gap());
        assertEquals(Kind.PARTIAL, book.record(new Fight(IV, 200, false), 40).kind());
        book.record(new Fight(new Tier(SlayerLevels.WOLF, 4), 52300, true), 50);
        book.record(new Fight(new Tier(SlayerLevels.ZOMBIE, 5), 72400, true), 60);
        assertEquals(3, book.fights(IV));
        assertEquals(3500 / 3.0, book.average(IV));
        assertEquals(new FightRecords.Best(1000, 20), book.best(IV).orElseThrow());
        assertEquals("Revenant V 1m 12.4s · Revenant IV 1.0s · Sven IV 52.3s", book.summary());
    }

    @Test
    void repairsOnlyOnCleanKill(@TempDir Path folder) {
        var book = records(folder);
        for (String bad : new String[]{"", "123", "x;1", "-1;1", "1;-2", "1800001;0", "1;2;3", "1;"}) {
            book.tracker().setLabel("boss_best_zombie_4", bad);
            assertTrue(book.best(IV).isEmpty());
            assertEquals(Kind.FIRST, book.record(new Fight(IV, 200, true), 8).kind());
            assertEquals("200;8", book.tracker().label("boss_best_zombie_4").orElseThrow());
        }
    }

    @Test
    void theSameTimeOnScreenIsNoRecordAndQuestOnlyRecordsAreKnown(@TempDir Path folder) {
        var book = records(folder);
        book.record(new Fight(IV, 1240, true), 10);
        assertEquals(Kind.SLOWER, book.record(new Fight(IV, 1160, true), 20).kind());
        var wolf = new Tier(SlayerLevels.WOLF, 4);
        book.recordQuest(wolf, 90_000, 30);
        assertEquals(java.util.List.of("revenant 4", "sven 4"), book.known());
    }

    @Test
    void timesFromTheOldClockAreNotCompared(@TempDir Path folder) {
        var book = records(folder);
        book.tracker().setLabel("best_zombie_4", "3700;5");
        book.tracker().add("fights_zombie_4", 2);
        book.tracker().add("fight_ms_zombie_4", 8000);
        assertEquals(0, book.average(IV));
        assertEquals(Kind.FIRST, book.record(new Fight(IV, 1500, true), 10).kind());
        assertEquals(1500, book.average(IV));
        assertEquals(3, book.fights(IV));
    }
}
