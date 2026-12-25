package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class AccessoryPatternsTest {
    @Test void wholeLines() throws Exception {
        for (var field : AccessoryPatterns.class.getDeclaredFields()) {
            if (field.getType() != TextPattern.class) continue;
            var pattern = (TextPattern) field.get(null);
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches());
                if (pattern != AccessoryPatterns.SPACER) {
                    assertTrue(pattern.compiled().matcher(AccessoryBag.clean("\uE067" + example)).matches());
                }
            }
            for (String bad : List.of("Accessory Power: 1,290", "Total: 419 Accessory Power",
                    "Kills to next upgrade: 1,200/2,500", "rarity upgrade!", "  Rarity", "")) {
                assertFalse(pattern.compiled().matcher(bad).matches());
            }
        }
    }
}
