package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class GoldorPatternsTest {
    @Test
    void examplesAndQuotes() {
        for (var pattern : GoldorPatterns.ALL) {
            for (String text : pattern.examples()) assertTrue(pattern.compiled().matcher(text).matches());
        }
        var gate = GoldorPatterns.GATE.compiled();
        assertTrue(gate.matcher("  The gate has been destroyed! ").matches());
        for (String prefix : List.of("[MVP+] Alex: ", "Party > Alex: ")) {
            assertFalse(gate.matcher(prefix + "The gate has been destroyed!").matches());
        }
    }

    @Test
    void exactTags() {
        for (var kind : GoldorBoard.Kind.values()) {
            for (String name : List.of("Inactive", "Inactive Terminal", "Not Activated", "CLICK HERE",
                    "Terminal Active", "Activated", "[Lv100] Wither Guard 1M❤")) {
                for (String pad : List.of("", "  ", "\uE123 ", " \uE124")) {
                    assertEquals(kind.tag.examples().contains(name),
                            kind.tag.compiled().matcher(pad + name + pad).matches(), name);
                }
            }
        }
    }
}
