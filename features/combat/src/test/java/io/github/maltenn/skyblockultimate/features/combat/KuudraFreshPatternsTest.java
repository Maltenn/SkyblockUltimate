package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraFreshPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class KuudraFreshPatternsTest {
    static final String OWN = "Your Fresh Tools Perk bonus doubles your building speed for the next 10 seconds!";

    @Test
    void observedExamplesAndDurationVariants() {
        var catalog = new PatternCatalog();
        catalog.observed("Odin KuudraUtils.kt and FreshTools.kt ownFreshRegex", SELF);
        catalog.observed("Odin KuudraUtils.kt partyFreshRegex", PARTY);
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (String text : entry.declared().examples()) {
                var match = catalog.compiled(entry.declared()).matcher(text);
                assertTrue(match.matches(), text);
                if (entry.declared() == PARTY) assertEquals("Alex", match.group("player"));
                else assertEquals("10", match.group("seconds"));
            }
        }
        var five = SELF.compiled().matcher(OWN.replace("10", "5"));
        assertTrue(five.matches());
        assertEquals("5", five.group("seconds"));
        assertTrue(SELF.compiled().matcher(OWN.replace("10 seconds", "1 second")).matches());
    }

    @Test
    void wholeLinesOnly() {
        for (String text : List.of("Party > Alex: fresh tools in 5", "Party > Alex: FRESH!!!x",
                "Guild > Alex: FRESH", "xParty > Alex: FRESH", "Party > Alex: FRESH!!")) {
            assertFalse(PARTY.compiled().matcher(text).find());
        }
        assertFalse(SELF.compiled().matcher("Alex: " + OWN).find());
        assertFalse(SELF.compiled().matcher(OWN + " extra").find());
    }
}
