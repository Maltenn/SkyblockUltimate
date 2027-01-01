package io.github.maltenn.skyblockultimate.platform.menu;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SkyblockMenusTest {
    private static final GameContext HYPIXEL = new GameContext(true, false, Optional.empty());

    @Test
    void anotherGameOfHypixelIsElsewhere() {
        assertTrue(SkyblockMenus.next(false, HYPIXEL, true, true, true));
        assertFalse(SkyblockMenus.next(true, GameContext.skyblock("hub"), true, true, true));
    }

    @Test
    void aWarpKeepsTheLastAnswerUntilThePlaceIsNamed() {
        assertFalse(SkyblockMenus.next(false, GameContext.NOWHERE, false, true, true));
        assertFalse(SkyblockMenus.next(false, HYPIXEL, false, true, false));
        assertTrue(SkyblockMenus.next(true, HYPIXEL, false, true, true));
    }

    @Test
    void anotherServerIsElsewhereAndAnOwnWorldIsNot() {
        assertTrue(SkyblockMenus.next(false, GameContext.NOWHERE, false, true, false));
        assertFalse(SkyblockMenus.next(true, GameContext.NOWHERE, false, false, false));
    }
}
