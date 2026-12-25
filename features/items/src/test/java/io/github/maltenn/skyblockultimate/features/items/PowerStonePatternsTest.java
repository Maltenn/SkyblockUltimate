package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStonePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PowerStonePatternsTest {
    @Test void examplesAndBoundaries() {
        for (var pattern : ALL) for (String line : pattern.examples())
            assertTrue(pattern.compiled().matcher(line).matches(), line);
        assertFalse(READ_MP.compiled().matcher("You have: 1,347 + 6 ✎").matches());
        assertFalse(TIER.compiled().matcher("Starter Power Stone").matches());
        for (String level : List.of("XXV", "15")) {
            var m = COMBAT_REQUIRED.compiled().matcher("Combat level required: " + level);
            assertTrue(m.matches());
            assertEquals(level, m.group("level"));
        }
    }

    @Test void amountsAndIcons() {
        String[] amounts = {"325.47", "743.93", "100", "-324", "3.35", "1,234.5"};
        String[] icons = {"\uE010", null, "\uE008", "\uE010", "❤", null};
        String[] names = {"Health", "Crit Damage", "Defense", "Health", "Health", "Crit Damage"};
        int i = 0;
        for (String example : STAT_LINE.examples()) {
            var m = STAT_LINE.compiled().matcher(example);
            assertTrue(m.matches());
            assertEquals(amounts[i], m.group("amount"));
            assertEquals(icons[i], m.group("icon"));
            assertEquals(names[i++], m.group("name"));
        }
    }
}
