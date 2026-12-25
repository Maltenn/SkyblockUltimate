package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class MonolithPatternsTest {
    @Test void rewards() {
        var pattern = MonolithPatterns.FOUND;
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni DarkMonolithFeatures.kt mining.dwarves.darkmonolith.drop.chat.colorless", pattern);
        assertTrue(catalog.contains(pattern.key()));
        String[] coins = {"50,000", "2,500", null, null};
        String[] powder = {null, "1,000", "100", "3,000"};
        for (int i = 0; i < 4; i++) {
            String line = pattern.examples().get(i);
            for (String glyph : new String[]{"᠅ ", "\uE012 ", ""}) {
                var m = pattern.compiled().matcher(line.replace("᠅ ", glyph));
                assertTrue(m.matches());
                assertEquals(coins[i], m.group("coins"));
                assertEquals(powder[i], m.group("powder"));
                assertNull(m.group("other"));
            }
            for (String prefix : new String[]{"[MVP+] Name: ", "Party > Name: ", "Guild > Name: "})
                assertFalse(pattern.compiled().matcher(prefix + line).matches());
        }
        var m = pattern.compiled().matcher(MonolithPatterns.PREFIX + "unknown reward!");
        assertTrue(m.matches());
        assertEquals("unknown reward", m.group("other"));
    }
}
