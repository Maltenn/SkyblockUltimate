package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.PhantomleafPatterns.*;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

class PhantomleafPatternsTest {
    @Test void examples() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni PhantomleafSolver.kt poof", START);
        catalog.observed("SkyHanni PhantomleafSolver.kt found", FOUND);
        catalog.observed("SkyHanni PhantomleafSolver.kt failure", FAILED);
        assertEquals(ALL.size(), catalog.entries().size());
        for (var pattern : ALL) {
            assertTrue(catalog.contains(pattern.key()));
            for (var example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches());
                for (var other : ALL) if (other != pattern) assertFalse(other.compiled().matcher(example).matches());
            }
        }
        assertFalse(START.compiled().matcher("Steve: Phantomleaf: Poof! Try and find me!").matches());
    }
}
