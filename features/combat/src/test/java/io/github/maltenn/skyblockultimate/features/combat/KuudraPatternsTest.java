package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class KuudraPatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        catalog.observed("Skyblocker Kuudra.java, Odin SplitsManager.kt", CLEARED);
        catalog.observed("Odin SplitsManager.kt and Misc.kt", END);
        catalog.observed("Odin SplitsManager.kt (shape only)", EATEN, POD);
        catalog.observed("SkyHanni KuudraApi.kt chat.complete", DOWN);
        catalog.observed("Odin KuudraUtils.kt and SupplyHelper.kt", KuudraPrePatterns.START);
        catalog.observed("Skyblocker Kuudra.java", ELLE, SUPPLIES, READY, LAIR);
        catalog.observed("Odin KuudraUtils.kt", COLLECTED, TIER);
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (var sample : entry.declared().examples()) {
                assertTrue(catalog.compiled(entry.declared()).matcher(sample).matches(), sample);
            }
        }
        assertFalse(END.compiled().matcher(CLEARED.examples().getFirst()).matches());
        assertFalse(DOWN.compiled().matcher("Party > Alex: KUUDRA DOWN!").matches());
        assertFalse(EATEN.compiled().matcher("Elle has been eaten by Kuudra!").matches());
        assertFalse(EATEN.compiled().matcher("[VIP] Elle has been eaten by Kuudra!").matches());
        assertFalse(POD.compiled().matcher("Party > Alex: " + POD.examples().getFirst()).matches());
    }
}
