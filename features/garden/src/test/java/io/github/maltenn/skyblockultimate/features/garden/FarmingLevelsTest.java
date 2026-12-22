package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;

class FarmingLevelsTest {
    @Test void curve() {
        assertEquals(55172425, FarmingLevels.cumulative(50));
        assertEquals(111672425, FarmingLevels.cumulative(60));
        assertEquals(50, FarmingLevels.level(4.3e6));
        assertEquals(59, FarmingLevels.level(7e6));
        assertEquals(49, FarmingLevels.level(4e6));
    }

    @Test void maxAndCap() {
        var zero = OptionalDouble.of(0);
        var empty = OptionalDouble.empty();
        assertEquals(-1, FarmWeightReaders.level(new SkillXpGained("Farming", 1, empty, empty, zero)));
        assertEquals(-1, FarmWeightReaders.level(new SkillXpGained("Farming", 1, OptionalDouble.of(55172425), zero, empty)));
        assertEquals(60, FarmWeightReaders.level(new SkillXpGained("Farming", 1, OptionalDouble.of(111672425), zero, empty)));
        assertEquals(50, FarmWeightReaders.level(new SkillXpGained("Farming", 1, zero, OptionalDouble.of(4.3e6), empty)));
    }
}
