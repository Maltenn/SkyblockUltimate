package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class XpLevelTest {
    private final XpLevel level = new XpLevel();

    private List<OptionalLong> gain(long xp) {
        return level.onGain(5, OptionalLong.of(xp), OptionalLong.of(100));
    }

    @Test
    void wrapLeadsTabOnlyOnce() {
        level.seed(302, 98, 100);
        assertEquals(2, level.toNext().orElseThrow());
        assertEquals(List.of(OptionalLong.of(303)), gain(3));
        level.seed(302, 98, 100);
        assertTrue(gain(8).isEmpty());
        assertTrue(level.onLevel(303).isEmpty());
        assertEquals(92, level.toNext().orElseThrow());
    }

    @Test
    void tabLeadsWrapAndInitialReadingIsSilent() {
        assertTrue(level.onLevel(6).isEmpty());
        level.seed(6, 98, 100);
        assertEquals(List.of(OptionalLong.of(7)), level.onLevel(7));
        assertTrue(gain(3).isEmpty());
        assertTrue(level.onLevel(7).isEmpty());
    }

    @Test
    void numberlessAndMissingProgress() {
        assertTrue(gain(98).isEmpty());
        assertEquals(List.of(OptionalLong.empty()), gain(3));
        assertTrue(level.nextUnlock().isEmpty());
        assertTrue(level.onLevel(303).isEmpty());
        level.onGain(1, OptionalLong.empty(), OptionalLong.empty());
        assertTrue(level.toNext().isEmpty());
    }

    @Test
    void unlocksUseCurrentFraction() {
        level.seed(6, 20, 100);
        assertEquals("Bazaar in 80 XP", level.nextUnlock().orElseThrow());
        level.seed(39, 70, 100);
        assertEquals("Level 40 prefix colour in 30 XP", level.nextUnlock().orElseThrow());
        level.seed(480, 0, 100);
        assertTrue(level.nextUnlock().isEmpty());
    }
}
