package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class KuudraRecordPatternsTest {
    @Test
    void wholeTitles() {
        var pattern = KuudraRecordPatterns.CHEST.compiled();
        for (String kind : List.of("Paid", "Free")) {
            for (String suffix : List.of(" Chest", " Chest Chest")) {
                var match = pattern.matcher(kind + suffix);
                assertTrue(match.matches());
                assertEquals(kind, match.group("kind"));
            }
        }
        for (String other : List.of("Wood Chest", "Large Chest", "My Paid Chest", "Paid Chest Loot"))
            assertFalse(pattern.matcher(other).find());
    }
}
