package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import org.junit.jupiter.api.Test;

class PetLevelsTest {
    @Test
    void dragonsUseTheSameCurveAsTheSharedTable() {
        var shared = new PetLeveling("GOLDEN_DRAGON", Rarity.LEGENDARY);
        for (int level = 1; level < 200; level++) {
            assertEquals(shared.cost(level), PetLevels.cost("Golden Dragon", Rarity.LEGENDARY, level), "level " + level);
        }
    }
}
