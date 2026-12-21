package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConsumeHintsTest {
    private static boolean matches(String... lore) {
        return ConsumeHints.consumable(ItemReader.read(Map.of("id", "JAR"), "Jar", List.of(lore), 1).orElseThrow());
    }

    @Test
    void matchesExamplesAndStripsEachLine() {
        for (var hint : ConsumeHints.ALL) {
            for (String example : hint.examples()) {
                assertTrue(hint.compiled().matcher(example).matches(), example);
                assertTrue(matches("Description", "  " + example + "  ", "RARE"), example);
            }
        }
        assertTrue(matches("Right-click to eat"));
        assertTrue(matches("Consumed on use."));
    }

    @Test
    void ignoresOtherActionsAndIncidentalMentions() {
        assertFalse(matches());
        for (String line : List.of("Left-click to consume!", "Click to consume!", "Right-click to consumes", "Consumes on Catch",
                "Instantly sell all Consumables", "Gain speed by consuming 5 Vitality.", "Consumables")) {
            assertFalse(matches(line), line);
        }
    }
}
