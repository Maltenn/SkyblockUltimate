package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class LividColorsTest {
    @Test
    void bothFamiliesAndDistinctCloneColors() {
        assertEquals(32, LividColors.ids().size());
        for (String dye : ("red yellow blue white black gray green brown lime pink magenta "
                + "purple light_blue light_gray cyan orange").split(" ")) {
            var wool = LividColors.forBlock("minecraft:" + dye + "_wool").orElseThrow();
            assertFalse(wool.accepted().isEmpty());
            assertEquals(wool, LividColors.forBlock("minecraft:" + dye + "_terracotta").orElseThrow());
        }
        var seen = EnumSet.noneOf(LividColors.class);
        for (String dye : "red yellow lime green blue magenta purple gray white".split(" ")) {
            var colors = LividColors.forBlock("minecraft:" + dye + "_wool").orElseThrow().accepted();
            assertTrue(Collections.disjoint(seen, colors));
            seen.addAll(colors);
        }
        assertTrue(LividColors.forBlock("minecraft:terracotta").isEmpty());
        assertTrue(LividColors.forBlock("minecraft:red_carpet").isEmpty());
        for (var color : LividColors.values()) assertEquals(color, LividColors.fromRgb(color.rgb));
        assertEquals(LividColors.RED, LividColors.fromRgb(0xfe5455));
    }
}
