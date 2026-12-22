package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraPrePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class KuudraPrePatternsTest {
    @Test
    void observedExamples() {
        var catalog = new PatternCatalog();
        catalog.observed("Odin KuudraUtils.kt, SupplyHelper.kt runStartRegex", START);
        catalog.observed("Odin NoPre.kt preRegex", WINDOW);
        catalog.observed("Odin NoPre.kt startRegex", FELL);
        catalog.observed("Odin NoPre.kt partyRegex", CALL);
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (String text : entry.declared().examples()) {
                var match = catalog.compiled(entry.declared()).matcher(text);
                assertTrue(match.matches(), text);
                assertTrue(match.reset(text.replace("!", "")).matches());
                if (entry.declared() == CALL) assertNotNull(CrateSpot.parse(match.group("spot")));
            }
        }
    }

    @Test
    void wholeMessagesOnly() {
        for (String text : List.of("Party > Alex: No Triangle! lol", "Guild > Alex: No Shop!", "Alex: No Shop!",
                "Party > Alex: No Pre!", "Party > Alex: Shop!")) assertFalse(CALL.compiled().matcher(text).matches());
        for (var pattern : List.of(START, WINDOW, FELL)) {
            assertFalse(pattern.compiled().matcher("Not again! Again?").matches());
            assertFalse(pattern.compiled().matcher("Head over to the main platform").matches());
            for (var old : List.of(KuudraPatterns.SUPPLIES, KuudraPatterns.COLLECTED, KuudraPatterns.READY,
                    KuudraPatterns.LAIR, KuudraPatterns.END)) {
                for (String text : old.examples()) assertFalse(pattern.compiled().matcher(text).matches());
                for (String text : pattern.examples()) assertFalse(old.compiled().matcher(text).matches());
            }
        }
    }
}
