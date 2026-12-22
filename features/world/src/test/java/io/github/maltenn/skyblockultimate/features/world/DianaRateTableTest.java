package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.api.item.Rarity.*;
import static io.github.maltenn.skyblockultimate.features.world.DianaRateTable.TABLE;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import org.junit.jupiter.api.Test;

class DianaRateTableTest {
    private int weight(Rarity tier) {
        return TABLE.creatures().stream().filter(c -> c.unlocked(tier)).mapToInt(DianaRateTable.Creature::weight).sum();
    }

    @Test
    void unlocks() {
        assertEquals(12, TABLE.creatures().size());
        assertEquals(9, TABLE.drops().size());
        assertEquals(5750, weight(LEGENDARY));
        assertEquals(5780, weight(MYTHIC));
        assertTrue(TABLE.creatures().stream().noneMatch(c -> c.unlocked(EPIC) && c.elusive()));
        assertEquals(2, DianaRateMath.calculate(EPIC, 100, 0).kills().size());
        assertEquals(5, DianaRateMath.calculate(LEGENDARY, 0, 0).kills().size());
        assertEquals(9, DianaRateMath.calculate(MYTHIC, 0, 0).kills().size());
    }
}
