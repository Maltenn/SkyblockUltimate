package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PadLabelTest {
    @Test
    void numbers() {
        check("One", "1");
        check("nineteen", "19");
        check("Twenty", "20");
        check("Twenty One", "21");
        check("twenty-one", "21");
        check("TwentyOne", "21");
        check("NINETY-NINE", "99");
        check("7", "7");
        check("007", "007");
    }

    @Test
    void names() {
        check("One Hundred", "OH");
        check("Base", "Bas");
        check("Iron Minions", "IM");
        check("a big iron farm", "ABI");
        check("🌟Blue", "🌟Bl");
        check("Blue teleport pad", "BTP");
        assertTrue(PadLabel.of("Close").isEmpty());
        assertTrue(PadLabel.of("  Teleport Pad").isEmpty());
    }

    private static void check(String name, String expected) {
        assertEquals(expected, PadLabel.of(name + " Teleport PAD").orElseThrow());
    }
}
