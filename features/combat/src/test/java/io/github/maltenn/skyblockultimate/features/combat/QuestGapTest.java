package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuestGapTest {
    private final Instant now = Instant.EPOCH;
    private final QuestGap gap = new QuestGap();

    @Test
    void oncePerEndAndStillCountsAfterReminder() {
        assertTrue(gap.secondsWithoutQuest(now).isEmpty());
        for (String reason : List.of("slain", "failed", "cancelled")) {
            gap.ended(reason, "Sven Packmaster IV", now);
            assertTrue(gap.due(now.plusMillis(3999), 4).isEmpty());
            assertEquals(new QuestGap.End(reason, "Sven Packmaster IV", now),
                    gap.due(now.plusSeconds(4), 4).orElseThrow());
            assertTrue(gap.due(now.plusSeconds(5), 4).isEmpty());
            assertEquals(5L, gap.secondsWithoutQuest(now.plusSeconds(5)).orElseThrow());
        }
    }

    @Test
    void sidebarProgressCancelsButLingeringBossDoesNot() {
        gap.ended("failed", "", now);
        gap.sidebar("", now);
        gap.sidebar("Slay the boss!", now);
        assertTrue(gap.open());
        gap.sidebar("1/200 Combat XP", now);
        assertTrue(gap.due(now.plusSeconds(5), 4).isEmpty());
        assertFalse(gap.open());
    }

    @Test
    void autoSlayerCancels() {
        gap.ended("slain", "", now);
        gap.started(now.plusSeconds(1));
        assertTrue(gap.due(now.plusSeconds(4), 4).isEmpty());
        assertTrue(gap.secondsWithoutQuest(now.plusSeconds(4)).isEmpty());
    }
}
