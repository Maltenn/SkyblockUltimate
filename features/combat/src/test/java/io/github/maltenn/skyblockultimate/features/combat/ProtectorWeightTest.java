package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProtectorWeightTest {
    @Test
    void baseAndFraction() {
        int place = 1;
        for (int base : List.of(200, 175, 150, 125, 110, 100, 100, 100, 90, 90, 80, 80, 70)) {
            assertEquals(base, ProtectorWeight.base(place++, 1));
        }
        assertEquals(10, ProtectorWeight.base(1, 0));
        assertEquals(137, ProtectorWeight.of(5, 88966, 9659033, 27));
        var fight = new ProtectorFight();
        fight.yourLine(100, 9);
        fight.damager(1, "Alex", 200);
        fight.zealotsLine(20);
        assertTrue(fight.result().orElseThrow().estimated());
    }

    @Test
    void inclusiveThresholds() {
        var all = List.of("Tier Boost Core (250)", "Protection VII (240)", "End Stone Protector Shard (240)");
        assertEquals(all, ProtectorWeight.reached(250));
        assertEquals(all.subList(1, 3), ProtectorWeight.reached(249));
        assertEquals(all.subList(1, 3), ProtectorWeight.reached(240));
        assertTrue(ProtectorWeight.reached(239).isEmpty());
    }
}
