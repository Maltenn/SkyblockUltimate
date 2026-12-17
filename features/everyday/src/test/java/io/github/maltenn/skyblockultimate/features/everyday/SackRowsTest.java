package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class SackRowsTest {
    @Test void summaryOnlyWithMultipleHoverParts() {
        String text = "[Sacks] +1,200 items, -3 items. (Last 30s.)";
        var hover = List.of("Added items:\n +1,200 Enchanted Diamond (Mining Sack)", "-3 Coal (Mining Sack)");
        var batch = SackRows.parse(new ChatReceived(text, hover), TextPattern::compiled);
        assertEquals(List.of(new SackRows.Row("Enchanted Diamond", 1200), new SackRows.Row("Coal", -3)), batch.rows());
        assertFalse(batch.incomplete());
        assertTrue(SackRows.parse(new ChatReceived("other", hover), TextPattern::compiled).rows().isEmpty());
        for (String line : List.of("and 2 other items", "unknown")) {
            var partial = SackRows.parse(new ChatReceived(text, List.of(hover.getFirst(), line)), TextPattern::compiled);
            assertTrue(partial.incomplete());
            assertEquals(1, partial.rows().size());
        }
    }
}
