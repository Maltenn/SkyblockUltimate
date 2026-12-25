package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

class ReadyPatternsTest {
    @Test
    void evidenceAndExamples() {
        var catalog = new PatternCatalog();
        catalog.observed("Feesh FishingBaitSackDisabledAlert.kt", ReadyPatterns.TOGGLE, ReadyPatterns.ITEM,
                ReadyPatterns.ACTION);
        catalog.observed("Feesh NonFishingArmorAlert.kt", ReadyPatterns.STAT);
        catalog.observed("Feesh ItemUtils.kt", ReadyPatterns.CARNIVAL, ReadyPatterns.BROKEN);
        catalog.add(ReadyPatterns.PEACE_TREATY, Confidence.VERIFIED, "SBU raw recordings of December 2026");
        assertEquals(ReadyPatterns.ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(entry.declared() == ReadyPatterns.PEACE_TREATY ? Confidence.VERIFIED : Confidence.OBSERVED,
                    entry.confidence());
            for (var example : entry.declared().examples()) {
                assertTrue(catalog.compiled(entry.declared()).matcher(example).matches(), example);
            }
        }
    }

    private String capture(TextPattern pattern, String text, String group) {
        var match = pattern.compiled().matcher(text);
        assertTrue(match.matches());
        return match.group(group);
    }

    @Test
    void stateAndActionAreOpposites() {
        for (String action : List.of("disable", "enable")) {
            assertEquals(action, capture(ReadyPatterns.ACTION, "Click to " + action + "!", "action"));
            assertEquals(action + "d", capture(ReadyPatterns.TOGGLE,
                    " Use Baits From Sacks are now " + action + "d! ", "state"));
        }
    }

    @Test
    void wholeNamesAndStatLabels() {
        for (String line : List.of("Health: +100", "Bonus Attack Speed: +5%", "Sea Creature Chance")) {
            assertFalse(ReadyPatterns.STAT.compiled().matcher(line).matches());
        }
        assertTrue(ReadyPatterns.CARNIVAL.compiled().matcher("Carnival Fishing Rod").matches());
        assertFalse(ReadyPatterns.CARNIVAL.compiled().matcher("Carnival Rod Case").matches());
    }
}
