package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SlayerLevelsTest {
    @Test
    void thresholdsAndCeilings() {
        var zombie = SlayerLevels.ZOMBIE;
        long xp = zombie.cumulative(7, 123_456);
        assertEquals(276_544, xp);
        assertEquals(7, zombie.levelFor(xp));
        assertEquals(58.8, zombie.percentInLevel(xp), 0.05);
        assertEquals(247, SlayerLevels.bossesNeeded(123_456, 500));
        assertEquals(83, SlayerLevels.bossesNeeded(123_456, 1500));
        assertEquals(0, SlayerLevels.bossesNeeded(0, 500));
        assertEquals(1400, SlayerLevels.VAMPIRE.cumulative(4, 1000));
        for (var line : SlayerLevels.values()) {
            assertEquals(-1, line.cumulative(line.maxLevel(), 0));
            assertEquals(line, SlayerLevels.fromBoss(line.boss));
            assertEquals(line, SlayerLevels.fromWord(line.word));
            for (int i = 0; i < line.maxLevel(); i++) {
                assertEquals(i + 1, line.levelFor(line.cumulative(i, 0)));
            }
        }
    }

    @Test
    void supportedTiersAndLabels() {
        assertEquals(SlayerLevels.WOLF, SlayerLevels.fromWord("Wolf"));
        assertEquals(SlayerLevels.BLAZE, SlayerLevels.fromBoss("Inferno Demonlord"));
        assertNull(SlayerLevels.Tier.parse("Inferno Demonlord V"));
        assertEquals(SlayerLevels.WOLF, SlayerLevels.fromBoss("Packmaster Soul"));
        assertNull(SlayerLevels.Tier.parse("Voidgloom Seraph V"));
        // Tier V since patch 0.28, under its own name in the fight.
        var soul = SlayerLevels.Tier.parse("Packmaster Soul V");
        assertEquals(SlayerLevels.Tier.parse("Sven Packmaster V"), soul);
        assertEquals(SlayerLevels.WOLF, soul.line());
        assertEquals(1500, soul.base());
        assertEquals(100_000, soul.cost());
        assertFalse(SlayerLevels.WOLF.opens(5, 6));
        assertTrue(SlayerLevels.WOLF.opens(5, 7));
        assertTrue(SlayerLevels.VAMPIRE.opens(5, 1));
        assertNull(SlayerLevels.Tier.parse("Voidgloom Seraph V"));
        assertEquals(150, SlayerLevels.Tier.parse("Riftstalker Bloodfiend V").base());
        assertEquals(150_000, SlayerLevels.Tier.parse("Inferno Demonlord IV").cost());
        var state = new SlayerLevelState(7, 276544, 123456, false, "chat");
        assertEquals(state, SlayerLevelState.parse(state.format()).orElseThrow());
        assertTrue(SlayerLevelState.parse("bad").isEmpty());
        assertTrue(SlayerLevelState.History.parse("NaN;1").isEmpty());
    }
}
