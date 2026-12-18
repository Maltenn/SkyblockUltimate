package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.combat.BestiaryPatterns.*;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

class BestiaryPatternsTest {
    @Test
    void examplesAndEvidence() {
        var catalog = new PatternCatalog();
        for (var p : ALL) {
            String source = p == TAB ? "SkyHanni GhostTracker.kt" : p == HIDDEN ? "SkyHanni BestiaryData.kt"
                    : p == MILESTONE ? "SkyHanni BestiaryAchievement.kt" : p == CAP || p == MAGIC_FIND
                    ? "SBO BestiaryReader.kt" : "SkyHanni BestiaryApi.kt";
            catalog.observed(source, p);
            for (String s : p.examples()) {
                var m = p.compiled().matcher(s);
                assertTrue(m.matches(), s);
                for (String group : p.compiled().namedGroups().keySet()) {
                    if (m.group(group) != null) assertFalse(m.group(group).isBlank());
                }
            }
        }
        assertEquals(15, catalog.entries().size());
        catalog.entries().forEach(e -> assertEquals(Confidence.OBSERVED, e.confidence()));
        var title = TITLE.compiled().matcher("(1/2) Bestiary ➜ The Catacombs");
        assertTrue(title.matches());
        assertEquals("Bestiary", title.group("parent"));
        assertEquals("The Catacombs", title.group("category"));
        assertTrue(TITLE.compiled().matcher("Farming ➜ Wheat").matches());
        assertFalse(NEXT.compiled().matcher("Progress: 100.0%").matches());
        assertFalse(KILLS.compiled().matcher("Kills: lots").matches());
        assertFalse(TAB.compiled().matcher("Ghost: 5/10").matches());
    }
}
