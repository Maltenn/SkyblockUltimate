package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TarantulaFightTest {
    private final TarantulaFight fight = new TarantulaFight(5);
    private final Mob boss = sample(1, 0, 50);
    private final Mob second = sample(2, 8, 100);

    private Mob sample(int id, double x, long hp) {
        return new Mob(id, id == 1 ? "Tarantula Broodfather" : "Conjoined Brood",
                OptionalInt.empty(), OptionalLong.of(hp), OptionalLong.empty(), true,
                Optional.of("Me"), true, List.of(), new Vec3(x, 64 + x, 0), Optional.empty());
    }

    @Test
    void repeatKeepsOriginalSpotAndTime() {
        assertTrue(fight.hatchlings(0).isEmpty());
        fight.read(boss, 0);
        assertEquals("broodfather", fight.phase());
        assertEquals(List.of(new TarantulaFight.Invulnerable(100)), fight.hatchlings(100));
        assertTrue(fight.read(sample(1, .7, 50), 200).isEmpty());
        assertTrue(fight.hatchlings(300).isEmpty());
        assertTrue(fight.read(sample(1, .75, 50), 400).isEmpty());
        assertEquals(List.of(new TarantulaFight.Vulnerable(.4, "moved")), fight.read(sample(1, .8, 50), 500));
        assertFalse(fight.invulnerable());
    }

    @Test
    void damageAndSafetyLimitBelowFive() {
        var low = new TarantulaFight(2);
        low.read(boss, 0);
        assertNull(low.phase());
        low.hatchlings(0);
        var hurt = sample(1, 0, 49);
        assertEquals(List.of(new TarantulaFight.Vulnerable(.2, "damaged")), low.read(hurt, 160));
        low.hatchlings(1000);
        assertTrue(low.read(hurt, 60999).isEmpty());
        assertEquals(List.of(new TarantulaFight.Vulnerable(60, "timeout")), low.read(hurt, 61000));
        assertEquals(List.of(new TarantulaFight.Gone()), low.died(1, 62000));
    }

    @Test
    void conjoinedAfterShortGap() {
        fight.read(boss, 0);
        fight.hatchlings(0);
        fight.read(null, 100);
        assertTrue(fight.hatchlings(200).isEmpty());
        assertEquals(List.of(new TarantulaFight.Vulnerable(3.1, "conjoined"), new TarantulaFight.Conjoined()),
                fight.read(second, 3099));
        assertEquals("conjoined", fight.phase());
        assertTrue(fight.read(second, 3200).isEmpty());
        assertTrue(fight.died(1, 3300).isEmpty());
        assertEquals(List.of(new TarantulaFight.Gone()), fight.died(2, 3400));
    }

    @Test
    void deathWaitsOnlyForSecondBoss() {
        fight.read(boss, 0);
        fight.hatchlings(0);
        assertEquals(List.of(new TarantulaFight.Vulnerable(1, "gone")), fight.died(1, 1000));
        assertNull(fight.visible());
        assertEquals(List.of(new TarantulaFight.Conjoined()), fight.read(second, 2000));
    }

    @Test
    void absenceExpiresAtThreeSeconds() {
        fight.read(boss, 0);
        fight.hatchlings(0);
        fight.read(null, 1000);
        assertTrue(fight.read(null, 3999).isEmpty());
        assertEquals(List.of(new TarantulaFight.Vulnerable(4, "gone"), new TarantulaFight.Gone()),
                fight.read(null, 4000));
        assertNull(fight.phase());
        assertTrue(fight.hatchlings(4010).isEmpty());
    }
}
