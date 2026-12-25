package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RareCropPatternsTest {
    @Test void wholeLines() {
        for (var pattern : RareCropPatterns.ALL) {
            for (String example : pattern.examples()) {
                var match = pattern.compiled().matcher(example);
                assertTrue(match.matches(), example);
                if (pattern != RareCropPatterns.CROP) continue;
                assertEquals(example.startsWith("VERY "), match.group("very") != null);
                assertEquals(example.endsWith("(automatically donated)"), match.group("donated") != null);
                assertEquals(example.split("! ")[1].split(" \\(")[0], match.group("item"));
                assertEquals(example.contains("137") ? "137.6" : example.contains("97") ? "97"
                        : example.contains("115") ? "115" : null, match.group("bonus"));
            }
        }
        var match = RareCropPatterns.CROP.compiled().matcher("");
        for (String glyph : List.of("", "☘", " \uE02B")) {
            assertTrue(match.reset("RARE CROP! Wild Strawberry Dye (+1,234.5" + glyph + ")").matches());
            assertEquals("1,234.5", match.group("bonus"));
            assertEquals("Wild Strawberry Dye", match.group("item"));
        }
        for (String other : List.of("RARE DROP! Mutant Nether Wart x9 (+134)", "RARE CROPS",
                "[MVP+] Name: RARE CROP! Cropie (+97)", "Dicer dropped 1x Enchanted Melon!")) {
            assertFalse(match.reset(other).matches());
        }
    }
}
