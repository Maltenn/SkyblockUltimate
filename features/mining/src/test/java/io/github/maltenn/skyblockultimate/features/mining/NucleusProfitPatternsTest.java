package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.NucleusProfitPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class NucleusProfitPatternsTest {
    static TextMatch match(TextPattern pattern, String line) {
        var matcher = pattern.compiled().matcher(line);
        assertTrue(matcher.matches(), line);
        return new TextMatch(pattern, line, matcher.toMatchResult());
    }

    @Test
    void boundaries() {
        match(LOOT, LOOT.examples().getFirst());
        assertFalse(LOOT.compiled().matcher("You've earned a Crystal Loot Bundle!").matches());
        for (String line : List.of("    REWARDS", "  REWARDS", LOOT.examples().getFirst(),
                "▬".repeat(64), "Pick it up near the Nucleus Vault!")) {
            assertFalse(REWARD.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void rewardGroups() {
        String[] items = {"Fine Amber Gemstone", "Flawed Amethyst Gemstone", "FTX 3070", "Pickonimbus 2000",
                "Glacite Jewel", "Enchanted Pork", "Enchanted Book (Lapidary I)", "Enchanted Book (Fortune IV)",
                "Enchanted Book", "Gemstone Powder", "Mithril Powder", "HOTM Experience", "Wishing Compass", "Treasurite"};
        for (int i = 0; i < items.length; i++) {
            var m = match(REWARD, REWARD.examples().get(i));
            assertEquals(items[i], m.group("item"));
            assertEquals(switch (i) {
                case 4 -> "10";
                case 5 -> "8";
                case 11 -> "800";
                default -> null;
            }, m.group("front"));
            assertEquals(switch (i) {
                case 1 -> "4";
                case 9, 10 -> "2,500";
                case 12 -> "3";
                default -> null;
            }, m.group("amount"));
        }
        assertEquals("Enchanted Book (Ice Cold I)", match(REWARD, "    Enchanted Book (Ice Cold I)").group("item"));
    }

    @Test
    void professorGroups() {
        String[] parts = {"Synthetic Heart", "Robotron Reflector", "Superlite Motor", "Synthetic Heart",
                "FTX 3070", "Electron Transmitter"};
        String[] left = {"5", "5", "4", "3", "2", "one"};
        for (int i = 0; i < 9; i++) {
            var m = match(PROFESSOR, PROFESSOR.examples().get(i));
            assertEquals(i < 6 ? parts[i] : null, m.group("part"));
            assertEquals(i < 6 ? left[i] : null, m.group("left"));
            assertEquals(i == 6 || i == 7 ? "You've brought me all of the components" : null, m.group("all"));
            assertEquals(i == 8 ? "Wait a minute. This will work just fine." : null, m.group("wait"));
        }
    }
}
