package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class FightTimerTest {
    private static final OptionalLong EMPTY = OptionalLong.empty();
    private static final OptionalLong MAX = OptionalLong.of(100);

    private FightTimer timer() {
        return new FightTimer(new RareBook.Encounter(1, RareKind.KING, RareBook.Owner.OWN, 100, 100,
                new Vec3(0, 0, 0), EMPTY, EMPTY, null), -1);
    }

    @Test
    void lossThenHealingAndHitPhases() {
        for (var max : new OptionalLong[]{EMPTY, MAX}) {
            var f = timer();
            f.observe(MAX, max, 100);
            f.observe(EMPTY, EMPTY, 200);
            assertFalse(f.started());
            f.observe(OptionalLong.of(99), max, 500);
            f.observe(MAX, max, 600);
            f.observe(EMPTY, EMPTY, 700);
            f.observe(OptionalLong.of(50), max, 900);
            assertTrue(f.full());
            assertEquals(500, f.millis(1000));
            assertEquals(900, f.alive(1000));
        }
    }

    @Test
    void partialAndUpperBound() {
        var f = timer();
        f.observe(OptionalLong.of(40), MAX, 200);
        f.observe(MAX, MAX, 300);
        assertFalse(f.full());
        assertEquals(300, f.millis(400));
        f = timer();
        f.observe(MAX, MAX, 100);
        f.observe(MAX, MAX, 500);
        assertTrue(f.oneHit());
        assertEquals(200, f.millis(700));
    }
}
