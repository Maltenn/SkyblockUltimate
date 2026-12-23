package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.List;
import org.junit.jupiter.api.Test;

class FrozenTreasurePatternsTest {
    private static final String PREFIX = "FROZEN TREASURE! You found ";

    @Test
    void observed() {
        for (var pattern : List.of(FrozenTreasurePatterns.FOUND, FrozenTreasurePatterns.COMPACT)) {
            for (String line : pattern.examples()) {
                var match = pattern.compiled().matcher(line);
                assertTrue(match.matches());
                assertEquals(line.substring(line.startsWith("COMPACT!") ? "COMPACT! You found an ".length()
                        : PREFIX.length(), line.length() - 1), match.group("item"));
            }
        }
        for (String item : List.of("Green Gift", "Red Gift", "Packed Ice", "Enchanted Ice", "Ice Bait",
                "Glacial Fragment", "Glacial Talisman", "Frozen Bait", "New Discovery")) {
            check(PREFIX + item + "!", item, null);
        }
        assertTrue(FrozenTreasurePatterns.COMPACT.compiled().matcher("COMPACT! You found a Stone!").matches());
    }

    @Test
    void extraForms() {
        check("  " + PREFIX + "Packed Ice!  ", "Packed Ice", null);
        check(PREFIX + "a Glacial Talisman!", "Glacial Talisman", null);
        check(PREFIX + "an Enchanted Ice!", "Enchanted Ice", null);
        check(PREFIX + "32x Packed Ice!", "Packed Ice", 32L);
        check(PREFIX + "Packed Ice x32!", "Packed Ice", 32L);
        check(PREFIX + "2,048x Packed Ice!", "Packed Ice", 2048L);
    }

    private void check(String line, String item, Long count) {
        var pattern = FrozenTreasurePatterns.FOUND;
        var matcher = pattern.compiled().matcher(line);
        assertTrue(matcher.matches(), line);
        var match = new TextMatch(pattern, line, matcher);
        assertEquals(item, match.group("item"));
        assertEquals(count, match.group("amount") == null ? null : match.number("amount"));
    }

    @Test
    void rejectsOtherMessages() {
        for (String line : List.of(PREFIX + "White Gift! (x2)", "FROZEN TREASURE!",
                "Frozen treasure! You found White Gift!", "[MVP+] Name: " + PREFIX + "White Gift!",
                PREFIX + "!", "COMPACT! You found an Enchanted Ice! x2", "PRISTINE! You found an Enchanted Ice!")) {
            for (var pattern : FrozenTreasurePatterns.ALL) assertFalse(pattern.compiled().matcher(line).matches());
        }
    }
}
