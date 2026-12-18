package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ProtectorFightTest {
    private final ProtectorFight fight = new ProtectorFight();

    @Test
    void rebasesOnAnyDecrease() {
        assertEquals(0, fight.zealots(10));
        assertEquals(9, fight.zealots(19));
        assertEquals(0, fight.zealots(18));
        assertEquals(3, fight.zealots(21));
        fight.reset();
        assertEquals(0, fight.zealots(22));
    }

    @Test
    void sidebarOverridesBodyAndSummaryNeedsBothLines() {
        fight.bodyHp(4, 5);
        assertEquals(4L, fight.hp());
        fight.hp(3);
        fight.bodyHp(2, 5);
        assertEquals(3L, fight.hp());
        fight.damager(1, "Alex", 400);
        fight.damager(2, "Pat", 300);
        fight.zealotsLine(120);
        assertTrue(fight.result().isEmpty());
        fight.yourLine(200, 3);
        var result = fight.result().orElseThrow();
        assertEquals(400, result.topDamage());
        assertEquals(275, result.weight());
        assertFalse(result.estimated());
        fight.reset();
        fight.yourLine(100, 1);
        assertTrue(fight.result().isEmpty());
        fight.zealotsLine(0);
        assertEquals(250, fight.result().orElseThrow().weight());
    }
}
