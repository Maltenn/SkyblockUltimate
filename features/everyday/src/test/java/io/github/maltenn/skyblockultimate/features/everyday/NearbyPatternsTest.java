package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class NearbyPatternsTest {
    @Test
    void onlyPlacedBucketTitlesHaveOwners() {
        var catalog = new PatternCatalog();
        var title = NearbyPatterns.CHUMCAP;
        catalog.add(title, Confidence.OBSERVED,
                "SkyHanni features/fishing/ChumBucketHider.kt and Feesh features/overlays/NearbyEntitiesCounter.kt");
        var pattern = catalog.compiled(title);
        for (String line : List.of("Sam's Chumcap Bucket", "Alex_7's Chumcap Bucket",
                "  [MVP+] Alex_7's Chumcap Bucket  ")) {
            var match = pattern.matcher(line);
            assertTrue(match.matches(), line);
            assertEquals(line.startsWith("Sam") ? "Sam" : "Alex_7", match.group("owner"));
        }
        for (String line : List.of("Alex's Chum Bucket", "Empty Chumcap Bucket", "3/10 Chums",
                "Your Chumcap Bucket trembles, it's an Agarimoo.")) {
            assertFalse(pattern.matcher(line).matches(), line);
        }
    }
}
