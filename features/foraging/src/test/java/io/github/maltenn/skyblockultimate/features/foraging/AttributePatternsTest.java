package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.AttributePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class AttributePatternsTest {
    @Test void wholeLinesAndIcons() {
        for (var pattern : ALL) {
            for (String line : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(line).matches());
                if (pattern.anchor().isEmpty()) continue;
                assertTrue(pattern.compiled().matcher("\uE010 " + line).matches());
                assertFalse(pattern.compiled().matcher("\uE010 \uE011 " + line).matches());
                assertFalse(pattern.compiled().matcher(line + " more").matches());
            }
        }
        assertTrue(SYPHONED.compiled().matcher("+1,000 A Attribute (Level 2) - 1,002 more to upgrade!").matches());
        assertTrue(TO_MAX.compiled().matcher("Syphon 1,111 shards to max!").matches());
        assertFalse(NAME.compiled().matcher("A".repeat(61)).matches());
    }

    @Test void nearbyText() {
        for (String s : List.of("Attribute Transfer", "Hunting Box", "(1/3) Hunting Box", "Fusion Box",
                "Attribute Menu Settings")) assertFalse(TITLE.compiled().matcher(s).matches());
        for (String s : List.of("Oddities", "Oddities ➜ Other")) assertFalse(BAZAAR.compiled().matcher(s).matches());
        for (String s : List.of("Source: Grove", "Source: Grove Shard", "Sources: Grove Shard (C1)"))
            assertFalse(SOURCE.compiled().matcher(s).matches());
        for (String s : List.of("▶ ID (Lowest to Highest)", "▶ Lowest Level"))
            assertFalse(FILTER.compiled().matcher(s).matches());
        for (String s : TO_MAX.examples()) assertFalse(BoxPatterns.SYPHON.compiled().matcher(s).matches());
        for (String s : BoxPatterns.SYPHON.examples()) assertFalse(TO_MAX.compiled().matcher(s).matches());
    }
}
