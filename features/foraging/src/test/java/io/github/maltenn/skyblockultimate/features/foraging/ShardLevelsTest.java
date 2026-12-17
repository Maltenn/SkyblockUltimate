package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.ShardLevels.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ShardLevelsTest {
    @Test void remainingCosts() {
        int[] totals = {96, 64, 48, 32, 24};
        for (var rarity : Rarity.values()) {
            assertEquals(totals[rarity.ordinal()], toMax(rarity, 0, 1).orElseThrow());
            assertEquals(rarity, Rarity.fromLetter(rarity.name().substring(0, 1)).orElseThrow());
            assertEquals(rarity, Rarity.fromWord(rarity.name()).orElseThrow());
        }
        assertEquals(68, toMax(Rarity.COMMON, 5, 2).orElseThrow());
        assertEquals(4, toMax(Rarity.RARE, 9, 4).orElseThrow());
        assertEquals(0, toMax(Rarity.EPIC, 10, 0).orElseThrow());
        assertTrue(toMax(Rarity.LEGENDARY, 9, 6).isEmpty());
        assertTrue(toMax(Rarity.COMMON, 11, 1).isEmpty());
        assertTrue(toMax(Rarity.COMMON, -1, 1).isEmpty());
    }
}
