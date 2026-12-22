package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.api.item.Rarity.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.RevealPlan.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.dungeons.RevealPlan.Loot;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RevealPlanTest {
    @Test
    void unknownThenQuotedWithStableTies() {
        var plan = new RevealPlan(List.of(new Loot(1, "", 9, COMMON), new Loot(5, "", -1, EPIC),
                new Loot(2, "", 5, COMMON), new Loot(3, "", 5, LEGENDARY),
                new Loot(6, "", -1, COMMON), new Loot(4, "", -1, EPIC)), 0, 2000, false);
        var order = List.of(6, 4, 5, 2, 3, 1);
        for (int i = 0; i < order.size(); i++) {
            int time = i == 5 ? 1910 : 300 + i * 1110 / 4;
            assertEquals(COVER, plan.phase(order.get(i), time - 1));
            assertEquals(FLASH, plan.phase(order.get(i), time));
        }
        assertEquals(1, plan.best().slot());
    }

    @Test
    void oneDropAndClockEdges() {
        var plan = new RevealPlan(List.of(new Loot(8, "", 1, COMMON)), 100, 2000, false);
        assertEquals(REAL, plan.phase(7, 100));
        assertEquals(COVER, plan.phase(8, 399));
        assertEquals(FLASH, plan.phase(8, 400));
        assertEquals(FLASH, plan.phase(8, 489));
        assertFalse(plan.finished(489));
        assertEquals(REAL, plan.phase(8, 490));
        assertTrue(plan.finished(490));
        assertTrue(plan.finished(Long.MAX_VALUE));
        assertEquals(COVER, plan.phase(8, -100));
    }

    @Test
    void fullChestFitsEvenAtOneSecond() {
        var drops = IntStream.range(0, 28).mapToObj(i -> new Loot(i, "", 28 - i, COMMON)).toList();
        var plan = new RevealPlan(drops, 0, 1000, true);
        assertEquals(FLASH, plan.phase(0, 300));
        assertEquals(FLASH, plan.phase(27, 999));
        for (var drop : drops) assertEquals(REAL, plan.phase(drop.slot(), 1000));
        assertTrue(plan.finished(1000));
    }
}
