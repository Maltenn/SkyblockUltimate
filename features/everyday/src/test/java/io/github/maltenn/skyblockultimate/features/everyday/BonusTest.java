package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.DistanceEnchant.*;

import org.junit.jupiter.api.Test;

class BonusTest {
    @Test
    void appliesCapAndRoundsToHundredths() {
        var bonus = new Bonus(LEGION);
        assertEquals(28.00, bonus.percent(20, 20));
        assertEquals(bonus.max(20), bonus.percent(20, 25));
        assertEquals(0, bonus.percent(0, 20));
        assertEquals(0, bonus.needed(25));
        assertEquals(8, bonus.needed(12));
        assertEquals(0.21, bonus.percent(3, 1));
        assertEquals(2.4, new Bonus(BOBBIN).percent(5, 4));
    }
}
