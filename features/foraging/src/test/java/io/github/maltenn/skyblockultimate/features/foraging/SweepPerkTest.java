package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class SweepPerkTest {
    @Test
    void publishedAndLore() {
        assertEquals(13, SweepPerk.fromPerksValue("Speed: 2/5\nSweep: 13/50 enabled\nOther: 9").orElseThrow());
        assertEquals(2, SweepPerk.fromPerksValue(" sweep : Level 2 / 50 disabled").orElseThrow());
        assertEquals(50, SweepPerk.fromPerksValue("Sweep: 50").orElseThrow());
        assertTrue(SweepPerk.fromPerksValue("Other Sweep: 2/50\nSweep: locked").isEmpty());
        assertEquals(2, SweepPerk.fromLore(List.of("Sweep", "Level 2/50 (+1)", "Level 50")).orElseThrow());
        assertEquals(50, SweepPerk.fromLore(List.of("Level 50")).orElseThrow());
    }

    @Test
    void costs() {
        assertEquals(8, SweepPerk.nextCost(0).orElseThrow());
        assertEquals(3375, SweepPerk.nextCost(13).orElseThrow());
        assertEquals(132651, SweepPerk.nextCost(49).orElseThrow());
        assertTrue(SweepPerk.nextCost(50).isEmpty());
    }
}
