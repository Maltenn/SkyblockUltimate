package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.DnaPatterns.*;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

class DnaPatternsTest {
    @Test void examples() {
        var catalog = new PatternCatalog();
        for (var pattern : ALL) catalog.add(pattern, io.github.maltenn.skyblockultimate.domain.text.Confidence.UNVERIFIED,
                "SkyHanni DnaAnalyzerSolver.kt");
        assertEquals(ALL.size(), catalog.entries().size());
        for (var pattern : ALL) {
            assertTrue(catalog.contains(pattern.key()));
            for (var example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches());
                for (var other : ALL) if (other != pattern) assertFalse(other.compiled().matcher(example).matches());
            }
        }
        for (String title : List.of("DNA", "Ultimate DNA Shard", "Crop Analyzer"))
            assertFalse(TITLE.compiled().matcher(title).matches());
        for (String name : List.of("Ultimate DNA", " Ultimate DNA", "Go Back", "Close"))
            assertFalse(STRAND.compiled().matcher(name).matches());
        var title = TITLE.compiled().matcher("Stoplight Petal DNA");
        assertTrue(title.matches());
        assertEquals("Stoplight Petal", title.group("crop"));
    }
}
