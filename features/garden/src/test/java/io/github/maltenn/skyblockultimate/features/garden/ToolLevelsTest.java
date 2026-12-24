package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.garden.ToolLevels.Needs;
import org.junit.jupiter.api.Test;

class ToolLevelsTest {
    private static final ToolLevels TABLE = ToolLevels.DEFAULT;

    private static ToolReading tool(int level, double xp) {
        return new ToolReading("HOE", "", "Hoe", level, xp);
    }

    @Test void table() {
        assertEquals(49, TABLE.steps().size());
        assertEquals(49_722_000, TABLE.steps().stream().mapToLong(Long::longValue).sum());
        assertEquals(1_000, TABLE.needed(1));
        assertEquals(1_250_000, TABLE.needed(39));
        assertEquals(1_300_000, TABLE.needed(40));
        assertEquals(5_500_000, TABLE.needed(49));
        assertEquals(200_000, TABLE.needed(50));
        assertFalse(TABLE.last(49));
        assertTrue(TABLE.last(50));
        assertEquals(200_000, TABLE.needed(51));
    }

    @Test void stuckFromTheExactAmountButNeverAtTheLastLevel() {
        assertFalse(TABLE.stuck(tool(39, 1_249_999.9)));
        assertTrue(TABLE.stuck(tool(39, 1_250_000)));
        assertTrue(TABLE.stuck(tool(49, 5_500_001)));
        assertFalse(TABLE.stuck(tool(50, 200_000)));
        assertFalse(TABLE.stuck(tool(50, 9_000_000)));
    }

    @Test void overclockerFromLevelForty() {
        assertEquals(Needs.UPGRADE, ToolLevels.needs(1));
        assertEquals(Needs.UPGRADE, ToolLevels.needs(39));
        assertEquals(Needs.OVERCLOCK, ToolLevels.needs(40));
        assertEquals(Needs.OVERCLOCK, ToolLevels.needs(49));
    }

    @Test void percentIsFullOnlyWhenTheAmountIsThere() {
        assertEquals(0, ToolLevelCard.percent(0, 1_000));
        assertEquals(99, ToolLevelCard.percent(5_499_999, 5_500_000));
        assertEquals(100, ToolLevelCard.percent(1_000, 1_000));
        assertEquals(100, ToolLevelCard.percent(2_000, 1_000));
    }

    @Test void capsuleLine() {
        for (var pattern : ToolLevelPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        var match = ToolLevelPatterns.CAPSULE.compiled().matcher("OVERFLOW! Your Melon Dicer has just dropped an Tool Exp Capsule!");
        assertTrue(match.matches());
        assertEquals("Melon Dicer", match.group("tool"));
        String line = ToolLevelPatterns.CAPSULE.examples().getFirst();
        assertFalse(match.reset("[MVP+] Name: " + line).matches());
        assertFalse(match.reset(line + " gg").matches());
    }
}
