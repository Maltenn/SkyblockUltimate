package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class RareRewardListTest {
    @Test
    void defaultsCustomNamesAndThreshold() {
        var defaults = new RareRewardList(RareRewardList.DEFAULTS);
        assertEquals(18, RareRewardList.DEFAULTS.split(",").length);
        for (String name : RareRewardList.DEFAULTS.split(", ")) {
            assertTrue(defaults.rare(name, OptionalDouble.empty(), 0));
        }
        var list = new RareRewardList("  apple, SHINY Pear, ");
        assertTrue(list.rare("Shiny Apple", OptionalDouble.empty(), 10));
        assertTrue(list.rare("Pear", OptionalDouble.empty(), 10));
        assertFalse(list.rare("Shadow Warp", OptionalDouble.of(100), 0));
        assertFalse(list.rare("Other", OptionalDouble.of(9.99), 10));
        assertTrue(list.rare("Other", OptionalDouble.of(10), 10));
    }
}
