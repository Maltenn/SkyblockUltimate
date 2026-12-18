package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class BroodPatternsTest {
    @Test
    void catalogueEvidence() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni SpidersDenApi.kt (combat.spidersden.broodmother)", BroodPatterns.SIDEBAR);
        assertEquals(BroodPatterns.ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (var example : entry.declared().examples()) {
                assertTrue(catalog.compiled(entry.declared()).matcher(example).matches());
            }
        }
    }

    @Test
    void matchesOnlyTheNamedLine() {
        for (var example : BroodPatterns.SIDEBAR.examples()) {
            var m = BroodPatterns.SIDEBAR.compiled().matcher(example);
            assertTrue(m.matches());
            assertEquals(example.substring(13).replace("!", ""), m.group("stage"));
        }
        for (var example : AreaBosses.BROOD_TAB.examples()) {
            assertTrue(AreaBosses.BROOD_TAB.compiled().matcher(example).matches());
        }
        for (var other : List.of("Soon", "Alive!", "Spider's Den", "Broodmother: Maybe")) {
            assertFalse(BroodPatterns.SIDEBAR.compiled().matcher(other).matches());
        }
    }
}
