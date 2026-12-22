package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class QueuePatternsTest {
    @Test void examplesAndWhitespace() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyOcean QueueEstimate.kt", QueuePatterns.QUEUE);
        for (String example : QueuePatterns.QUEUE.examples()) {
            assertTrue(catalog.compiled(QueuePatterns.QUEUE).matcher(example).matches());
        }
        assertEquals(java.util.List.of(12L, 1L, 1204L), QueuePatterns.QUEUE.examples().stream()
                .map(QueuePatterns::position).toList());
        assertEquals(1204, QueuePatterns.position("  You are #1,204 in the queue! "));
    }

    @Test void onlyWholeServerTitles() {
        for (String text : new String[]{"Position: #2 Since: 00:01", "Queued: The Catacombs",
                "[MVP+] Alex: You are #3 in the queue!", "You are #3 in the queue! Hurry",
                "You are # in the queue!", "You are #1,20 in the queue!",
                "You are #123,456,789,123,456,789,123 in the queue!"}) {
            assertEquals(0, QueuePatterns.position(text), text);
        }
    }
}
