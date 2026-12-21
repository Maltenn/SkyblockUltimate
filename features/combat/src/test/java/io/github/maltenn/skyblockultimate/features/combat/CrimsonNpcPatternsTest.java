package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrimsonNpcPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class CrimsonNpcPatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni PabloHelper.kt crimson.pablo.helper", PABLO);
        catalog.observed("SkyHanni SirihHelper.kt crimson.sirih.helper.colorless", SIRIH);
        catalog.observed("SkyHanni AvoriusHelper.kt crimson.avorius.helper", AVORIUS);
        catalog.observed("SkyHanni data/model/TabWidget.kt REPUTATION", FACTION);
        for (var pattern : ALL) {
            var compiled = catalog.compiled(pattern);
            for (var example : pattern.examples()) {
                assertTrue(compiled.matcher(example).matches(), example);
                assertTrue(compiled.matcher("  " + example + "  ").matches());
                assertFalse(compiled.matcher("Guild > A: " + example).matches());
            }
            for (var bad : List.of("[NPC] Pablo: Thanks!", "Party > Alex: [NPC] Pablo: Could you bring me an Enchanted Dandelion?",
                    "[NPC] Pablo: Could you bring me an ?", "[NPC] Sirih: Oink oink, thank you.",
                    "[NPC] Sirius: Oink.", "Oink.", "[NPC] Avorius: Thank you.", "[NPC] Avorius: I am quite thirsty",
                    "Reputation:", "[NPC] Pablo: Could you bring me a Rose today.")) {
                assertFalse(compiled.matcher(bad).matches(), bad);
            }
        }
    }

    @Test
    void variants() {
        for (String call : List.of("", "✆ ", "✆")) {
            for (String example : PABLO.examples()) {
                for (String article : List.of("a", "an")) {
                    String text = example.replace("✆ ", "").replace(": ", ": " + call).replace(" an ", " " + article + " ");
                    var match = PABLO.compiled().matcher(text);
                    assertTrue(match.matches(), text);
                    assertEquals("Enchanted Dandelion", match.group("flower"));
                }
            }
            for (String end : List.of(".", "?", "!")) {
                assertTrue(SIRIH.compiled().matcher("[NPC] Sirih: " + call + "Oink" + end).matches());
            }
        }
        for (String faction : List.of("Mage", "Barbarian")) {
            var match = FACTION.compiled().matcher(faction + " Reputation: 123");
            assertTrue(match.matches());
            assertEquals(faction, match.group("faction"));
        }
    }
}
