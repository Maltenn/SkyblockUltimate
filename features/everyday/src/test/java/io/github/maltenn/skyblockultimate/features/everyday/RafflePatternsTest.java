package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.RafflePatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class RafflePatternsTest {
    @Test void observedExamples() {
        var catalog = new PatternCatalog();
        Raffle.registerPatterns(catalog::observed, catalog::unverified);
        assertEquals(5, catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            assertTrue(entry.source().contains("Skyblocker"));
        }
        for (var pattern : ALL) {
            assertTrue(catalog.contains(pattern.key()));
            for (var example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
            }
        }
    }

    @Test void wholeLines() {
        for (var title : List.of("Raffle Tasks (2/3)", "Raffle", "Previous Raffles Rewards")) {
            assertTrue(RaffleRead.kind(title).isEmpty());
        }
        for (var line : List.of("INCOMPLETE TASKS", "Status: COMPLETE", "COMPLETED", "incomplete")) {
            assertFalse(TASK_STATE.compiled().matcher(line).matches());
        }
        for (var line : List.of("INCOMPLETE", " INCOMPLETE ", "COMPLETE")) {
            var match = TASK_STATE.compiled().matcher(line);
            assertTrue(match.matches());
            assertEquals(line.strip(), match.group("state"));
        }
        assertTrue(PRIZE_WAITING.compiled().matcher("  Click to reveal your prize!  ").matches());
        assertFalse(PRIZE_WAITING.compiled().matcher("Click to reveal your prize").matches());
        assertTrue(PRIZE_CLAIMED.compiled().matcher(" You claimed your prize! ").matches());
        assertFalse(PRIZE_CLAIMED.compiled().matcher("You claimed your prize! Click").matches());
    }
}
