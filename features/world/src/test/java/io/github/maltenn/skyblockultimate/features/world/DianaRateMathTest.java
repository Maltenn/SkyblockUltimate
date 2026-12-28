package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.api.item.Rarity.*;
import static io.github.maltenn.skyblockultimate.features.world.DianaMagicReward.CHIMERA;
import static io.github.maltenn.skyblockultimate.features.world.DianaRateMath.*;
import static io.github.maltenn.skyblockultimate.features.world.RareKind.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DianaRateMathTest {
    @Test
    void trackingReweightsThePool() {
        var legendary = calculate(LEGENDARY, 0, 0).rares();
        assertEquals(1.304, legendary.get(INQUISITOR) * 100, .001);
        assertFalse(legendary.containsKey(KING));
        var mythic = calculate(MYTHIC, 0, 0).rares();
        assertEquals(1.298, mythic.get(INQUISITOR) * 100, .001);
        assertEquals(.260, mythic.get(KING) * 100, .001);
        var tracked = calculate(MYTHIC, 30, 0).rares();
        assertEquals(1.671, tracked.get(INQUISITOR) * 100, .001);
        assertNotEquals(1.69, tracked.get(INQUISITOR) * 100, .001);
        assertEquals(.334, tracked.get(KING) * 100, .001);
        assertEquals(tracked.get(INQUISITOR), tracked.get(SPHINX));
        assertEquals(tracked.get(KING), tracked.get(MANTICORE));
        assertEquals("1.67% · 1 in 60", odds(tracked.get(INQUISITOR)));
    }

    @Test
    void dropsDrynessAndDisplay() {
        assertEquals(.02, calculate(LEGENDARY, 0, 0).kills().get(CHIMERA));
        double boosted = calculate(LEGENDARY, 0, 150).kills().get(CHIMERA);
        assertEquals(.05, boosted);
        assertEquals(.01, share(boosted));
        // The cap is 500 since patch 0.27.3.
        assertEquals(.12, calculate(LEGENDARY, 0, 500).kills().get(CHIMERA), 1e-9);
        assertEquals(.12, calculate(LEGENDARY, 0, 900).kills().get(CHIMERA), 1e-9);
        assertEquals(.15, calculate(MYTHIC, 0, 10000).kills().get(CHIMERA), 1e-9);
        assertTrue(dry(.02, 50).isEmpty());
        assertEquals(Math.pow(.98, 51), dry(.02, 51).orElseThrow());
        assertEquals("12.5%", percent(.125));
        assertEquals("5.00% · 1 in 20", odds(boosted));
    }
}
