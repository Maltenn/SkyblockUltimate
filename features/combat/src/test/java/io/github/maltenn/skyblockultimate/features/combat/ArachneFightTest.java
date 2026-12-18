package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.ArachneCountdown.Kind.*;
import static io.github.maltenn.skyblockultimate.features.combat.ArachneFight.State.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.util.*;
import org.junit.jupiter.api.Test;

class ArachneFightTest {
    private final ArachneFight fight = new ArachneFight();

    private static Mob boss(int level, long hp, long max) {
        return new Mob(1, "Arachne", OptionalInt.of(level), OptionalLong.of(hp), OptionalLong.of(max),
                false, Optional.empty(), false, List.of(), ArachneCountdown.ALTAR, Optional.empty());
    }

    @Test
    void timing() {
        fight.start(CALLING, 1000);
        assertEquals(600, fight.despawn(1000));
        assertEquals(517, fight.despawn(84000));
        fight.down(84000);
        assertTrue(fight.damage(10, 3, 99000));
        assertEquals(new ArachneFight.Result(CALLING, false, 83000, true, 10L, 3), fight.result);
        assertFalse(fight.damage(20, 2, 99000));
    }

    @Test
    void phaseEdges() {
        fight.sighting(boss(500, 100, 100), 0, 0);
        assertEquals(List.of(50), fight.sighting(boss(500, 50, 100), 1, 1).thresholds());
        assertEquals(BROOD, fight.state);
        fight.sighting(null, 1, 2);
        assertTrue(fight.sighting(null, 0, 3).returned());
        assertFalse(fight.sighting(null, 0, 4).returned());
        fight.sighting(boss(500, 80, 100), 0, 5);
        assertEquals(List.of(20), fight.sighting(boss(500, 19, 100), 0, 6).thresholds());
        assertTrue(fight.sighting(boss(500, 18, 100), 0, 7).thresholds().isEmpty());
    }

    @Test
    void lateReadingAndBored() {
        assertTrue(fight.sighting(boss(300, 15, 100), 0, 0).thresholds().isEmpty());
        assertFalse(fight.startKnown);
        fight.bored(600000);
        assertEquals(BORED, fight.state);
        assertNull(fight.result);
    }

    @Test
    void levelsAndRunic() {
        for (int level : new int[]{87, 143, 300, 500}) {
            var late = new ArachneFight();
            late.sighting(boss(level, 1, 0), 0, 0);
            assertEquals(level == 143 || level == 500 ? CRYSTAL : CALLING, late.kind);
            late.down(5000);
            assertFalse(late.result.startKnown());
        }
        for (int max : new int[]{80000, 100000, 396000, 400000, 404001}) {
            var late = new ArachneFight();
            late.sighting(boss(0, 1, max), 0, 0);
            assertEquals(max >= 100000 ? CRYSTAL : CALLING, late.kind);
            assertEquals(max != 100000 && max != 404001, late.runic);
        }
    }
}
