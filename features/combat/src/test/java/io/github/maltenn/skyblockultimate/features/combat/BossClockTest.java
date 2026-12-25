package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BossClock.Edge.KILLED;
import static io.github.maltenn.skyblockultimate.features.combat.BossClock.Edge.SPAWNED;
import static io.github.maltenn.skyblockultimate.features.combat.BossClock.Edge.SPAWNING;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class BossClockTest {
    private final BossClock clock = new BossClock();
    private final Instant start = Instant.EPOCH;

    @Test
    void windowFollowsStageChangesOnly() {
        String[] stages = {"Slain", "Dormant", "Soon", "Awakening", "Imminent"};
        long[] bounds = {150, 120, 90, 60, 30, 0};
        for (int i = 0; i < stages.length; i++) {
            Instant now = start.plusSeconds(i * 15L);
            clock.brood(stages[i], now, 30);
            assertEquals(new BossClock.Window(bounds[i + 1], bounds[i]), clock.window(now));
            assertNull(clock.brood(stages[i], now.plusSeconds(4), 30));
            assertEquals(bounds[i] - 4, clock.window(now.plusSeconds(4)).latest());
        }
        assertEquals(new BossClock.Window(0, 0), clock.window(start.plusSeconds(500)));
        assertEquals(SPAWNED, clock.brood("Alive!", start.plusSeconds(501), 30).edge());
        assertNull(clock.window(start.plusSeconds(501)));
    }

    @Test
    void glitchAndReminderArePerCycle() {
        assertNull(clock.brood("Soon", start, 45));
        assertNull(clock.tick(start.plusSeconds(44), 45));
        assertEquals(45, clock.tick(start.plusSeconds(45), 45).seconds());
        assertNull(clock.brood("Imminent", start.plusSeconds(60), 45));
        clock.brood("Alive", start.plusSeconds(90), 45);
        assertNull(clock.brood("Imminent", start.plusSeconds(99), 45));
        assertEquals("alive", clock.broodStage());
        assertEquals(SPAWNING, clock.brood("Imminent", start.plusSeconds(101), 45).edge());
    }

    @Test
    void protectorResetAndProgressComparison() {
        assertNull(clock.protector("6", start));
        for (int n = 1; n <= 5; n++) {
            assertNull(clock.protector(Integer.toString(n), start));
            assertEquals(Integer.toString(n), clock.protectorStage());
        }
        assertEquals(SPAWNING, clock.protector("Awakening", start).edge());
        assertNull(clock.protector("Imminent", start));
        assertEquals("Protector", clock.next(start));
        assertEquals(SPAWNED, clock.protector("Summoned", start).edge());
        assertNull(clock.next(start));
        assertEquals(new BossClock.Change("Protector", KILLED, 12), clock.protector("1", start.plusSeconds(12)));
        clock.eyes(6);
        assertEquals("Dragon", clock.next(start));
        clock.protector("5", start.plusSeconds(13));
        assertEquals("Protector", clock.next(start));
    }

    @Test
    void protectorStageWordsCountLikeNumbers() {
        assertNull(clock.protector("Resting", start));
        assertNull(clock.protectorStage());
        assertNull(clock.next(start));
        var words = java.util.List.of("Dormant", "Agitated", "Disturbed");
        for (int n = 1; n <= words.size(); n++) {
            assertNull(clock.protector(words.get(n - 1), start));
            assertEquals(Integer.toString(n), clock.protectorStage());
        }
        assertEquals("Protector", clock.next(start));
        clock.protector("Summoned", start);
        assertEquals(new BossClock.Change("Protector", KILLED, 12), clock.protector("Resting", start.plusSeconds(12)));
        assertNull(clock.protectorStage());
    }

    @Test
    void dragonMergesRepeatedEyeAndEggSignals() {
        clock.eyes(6);
        assertEquals(6, clock.eyes());
        assertEquals("waiting", clock.dragonState());
        assertEquals(SPAWNING, clock.eyes(8).edge());
        assertEquals("spawning", clock.dragonState());
        assertNull(clock.eyes(8));
        assertEquals(SPAWNED, clock.dragonSpawn("Wise", start, false).edge());
        assertNull(clock.eyes(0));
        assertEquals("alive", clock.dragonState());
        assertEquals("Wise", clock.kind());
        assertEquals(17, clock.dragonDown(start.plusSeconds(17)).seconds());
        assertEquals("down", clock.dragonState());
        assertEquals("", clock.kind());
        assertNull(clock.next(start));
    }

    @Test
    void summonsCompeteWithLatestBoundAndExpire() {
        clock.brood("Imminent", start, 30);
        assertEquals(20, clock.summon(false, start).seconds());
        assertEquals("Arachne", clock.next(start));
        assertEquals(12, clock.arachneSeconds(start.plusSeconds(8)));
        assertNull(clock.tick(start.plusSeconds(21), 30));
        assertEquals("alive", clock.arachneState());
        assertNull(clock.arachneSeconds(start.plusSeconds(21)));
        assertEquals(SPAWNED, clock.arachneSpawn(start.plusSeconds(22)).edge());
        assertNull(clock.arachneSpawn(start.plusSeconds(23)));
        assertEquals(3, clock.arachneDown(start.plusSeconds(25)).seconds());
        clock.tick(start.plusSeconds(84), 30);
        assertEquals("down", clock.arachneState());
        clock.tick(start.plusSeconds(85), 30);
        assertNull(clock.arachneState());
        assertEquals(40, clock.summon(true, start.plusSeconds(86)).seconds());
        assertEquals("Broodmother", clock.next(start.plusSeconds(86)));
    }

    @Test
    void arachneWithoutADefeatLineEndsAtTheDespawnLimit() {
        clock.summon(false, start);
        assertEquals(SPAWNED, clock.arachneSpawn(start.plusSeconds(20)).edge());
        clock.tick(start.plusSeconds(679), 30);
        assertEquals("alive", clock.arachneState());
        clock.tick(start.plusSeconds(680), 30);
        assertNull(clock.arachneState());
        assertEquals(SPAWNED, clock.arachneSpawn(start.plusSeconds(700)).edge());
    }

    @Test
    void aNewSummonReplacesAnArachneWhoLeftUnseen() {
        clock.summon(false, start);
        clock.arachneSpawn(start.plusSeconds(20));
        assertEquals(new BossClock.Change("Arachne", SPAWNING, 40), clock.summon(true, start.plusSeconds(200)));
        assertEquals("summoning", clock.arachneState());
        assertEquals(SPAWNED, clock.arachneSpawn(start.plusSeconds(238)).edge());
    }
}
