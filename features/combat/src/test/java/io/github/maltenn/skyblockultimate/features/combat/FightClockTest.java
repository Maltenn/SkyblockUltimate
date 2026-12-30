package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class FightClockTest {
    private final FightClock clock = new FightClock();
    private static final String REV = "Revenant Horror IV";

    private void quest(String boss, String progress, long now) {
        clock.sidebar(Optional.of(new SlayerTracker.Quest(boss, progress, Optional.empty())), now);
    }

    private void arm(String boss) {
        quest(boss, "1/10 Kills", 0);
    }

    @Test
    void sidebarEdgeAndImmediateAutoSlayer() {
        arm(REV);
        quest(REV, SlayerTracker.SLAY, 1000);
        assertTrue(clock.running(1000).orElseThrow().clean());
        assertEquals(300, clock.slain(1312).orElseThrow().millis());
        quest(REV, "2/10 Kills", 1313);
        clock.ownBoss(2, Optional.empty(), 1400);
        quest(REV, SlayerTracker.SLAY, 2400);
        var next = clock.slain(2550).orElseThrow();
        assertTrue(next.clean());
        assertEquals(1150, next.millis());
        assertTrue(clock.slain(2551).isEmpty());
    }

    @Test
    void alreadyFightingOrSeenBeforeProgressIsOnlyAnEstimate() {
        quest(REV, SlayerTracker.SLAY, 5);
        assertFalse(clock.running(6).orElseThrow().clean());
        clock.ownBoss(1, Optional.of("03:00"), 7);
        assertFalse(clock.slain(8).orElseThrow().clean());
        for (int delay : new int[]{2000, 2001}) {
            quest(REV, "", 10);
            clock.ownBoss(1, Optional.empty(), 20);
            quest(REV, SlayerTracker.SLAY, 20 + delay);
            var result = clock.slain(3020).orElseThrow();
            assertFalse(result.clean());
            assertEquals(delay == 2000 ? 3000 : 1000, result.millis());
        }
    }

    private boolean timed(String boss, String timer) {
        arm(boss);
        clock.ownBoss(1, Optional.empty(), 100);
        clock.ownBoss(1, Optional.of(timer), 200);
        clock.ownBoss(1, Optional.of("0:09"), 300);
        return clock.slain(400).orElseThrow().clean();
    }

    @Test
    void firstReadableTagOnlyAndKnownLengthsOnly() {
        assertFalse(timed(REV, "02:10"));
        assertTrue(timed(REV, "02:58"));
        assertTrue(timed("Tarantula Broodfather V", "02:55"));
        assertFalse(timed("Sven Packmaster IV", "03:54"));
        assertTrue(timed("Voidgloom Seraph IV", "03:55"));
        assertTrue(timed("Inferno Demonlord IV", "0:09"));
        assertTrue(timed("Riftstalker Bloodfiend IV", "0:09"));
    }

    @Test
    void deathOnlyRefinesChatForTheLatestBodyWithinThreeSeconds() {
        for (int delay : new int[]{3000, 3001}) {
            arm("Tarantula Broodfather V");
            clock.ownBoss(1, Optional.empty(), 100);
            clock.bossDied(1, 300);
            clock.ownBoss(2, Optional.empty(), 400);
            clock.bossDied(2, 500);
            clock.bossDied(3, 600);
            assertEquals(delay == 3000 ? 400 : 3400, clock.slain(500 + delay).orElseThrow().millis());
        }
        arm(REV);
        clock.ownBoss(1, Optional.empty(), 100);
        clock.bossDied(1, 200);
        clock.ownBoss(2, Optional.empty(), 300);
        assertEquals(300, clock.slain(400).orElseThrow().millis());
    }

    @Test
    void countsFromTheBossItselfToItsEmptyNameTag() {
        // The order of Marc's 178 kills on 2026-12-30: sidebar, body 0.9 s later, tag at 0, message 1.4 s later.
        arm("Revenant Horror V");
        quest("Revenant Horror V", SlayerTracker.SLAY, 1000);
        clock.ownBoss(1, Optional.of("02:59"), 1900);
        clock.health(1, 10_000_000, 1900);
        clock.ownBoss(1, Optional.of("02:58"), 2500);
        clock.health(1, 0, 3800);
        clock.health(1, 0, 4500);
        clock.bossDied(1, 4800);
        var fight = clock.slain(5200).orElseThrow();
        assertTrue(fight.clean());
        assertEquals(1900, fight.millis());
    }

    @Test
    void healthThatComesBackWasNoDeathAndABossSeenLateKeepsTheSidebarStart() {
        arm(REV);
        quest(REV, SlayerTracker.SLAY, 1000);
        clock.ownBoss(1, Optional.empty(), 3001);
        clock.health(1, 0, 4000);
        clock.health(1, 500, 4100);
        assertEquals(4000, clock.slain(5000).orElseThrow().millis());
    }

    @Test
    void cancellationsAndMissingSidebarGrace() {
        arm(REV);
        assertTrue(clock.slain(1).isEmpty());
        for (int i = 0; i < 4; i++) {
            arm(REV);
            quest(REV, SlayerTracker.SLAY, 100);
            switch (i) {
                case 0 -> clock.failed(101);
                case 1 -> clock.reset();
                case 2 -> quest("Revenant Horror III", "1/10 Kills", 101);
                case 3 -> {
                    clock.sidebar(Optional.empty(), 101);
                    assertTrue(clock.running(5101).isPresent());
                }
            }
            assertTrue(clock.slain(6101).isEmpty());
        }
    }

    @Test
    void theDeadBossStartsNoNewFight() {
        arm(REV);
        clock.ownBoss(1, Optional.empty(), 100);
        assertTrue(clock.slain(20_000).isPresent());
        // The boss line can outlast the kill message, and the falling body is still read.
        quest(REV, SlayerTracker.SLAY, 20_050);
        clock.ownBoss(1, Optional.empty(), 20_100);
        assertTrue(clock.running(20_100).isEmpty());
        quest(REV, "Boss slain!", 20_500);
        clock.ownBoss(1, Optional.empty(), 20_600);
        assertTrue(clock.running(28_000).isEmpty());
        assertTrue(clock.slain(28_000).isEmpty());
        quest(REV, "1/10 Kills", 28_100);
        clock.ownBoss(2, Optional.empty(), 28_200);
        assertTrue(clock.slain(30_200).orElseThrow().clean());
    }

    @Test
    void theTagMovingToAnotherIdAtZeroHealthKeepsTheEnd() {
        arm(REV);
        clock.ownBoss(1, Optional.empty(), 1000);
        clock.health(1, 0, 2400);
        clock.ownBoss(2, Optional.empty(), 3000);
        clock.health(2, 0, 3000);
        assertEquals(1400, clock.running(3400).orElseThrow().millis());
        assertEquals(1400, clock.slain(3800).orElseThrow().millis());
    }

    @Test
    void aNewBodyWithHealthGoesOnFighting() {
        arm(REV);
        clock.ownBoss(1, Optional.empty(), 1000);
        clock.health(1, 0, 2400);
        clock.ownBoss(2, Optional.empty(), 3000);
        clock.health(2, 500, 3000);
        assertEquals(2800, clock.slain(3800).orElseThrow().millis());
    }
}
