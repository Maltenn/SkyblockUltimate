package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class EnchantBlockTest {
    @Test
    void descriptionsAndAbilityBoundary() {
        var lore = List.of("Strength: +100", "", "Wise V", "Uses less mana.", "Sharpness 6",
                "More damage.", "Second line.", "", "Ability II", "RARE SWORD");
        var block = EnchantBlock.find(lore, Map.of("ultimate_wise", 5, "sharpness", 7)).orElseThrow();
        assertFalse(block.packed());
        assertEquals(2, block.from());
        assertEquals(7, block.to());
        assertEquals(2, block.entries().size());
        assertEquals("ultimate_wise", block.entries().getFirst().id());
        assertEquals(List.of(3), block.entries().getFirst().descriptions());
        assertEquals(List.of(5, 6), block.entries().getLast().descriptions());
        assertEquals("6", block.entries().getLast().levelText());
        assertEquals(6, block.entries().getLast().level());
    }

    @Test
    void packedCountsAndLegacyNames() {
        var lore = List.of("Old Name III, Compact VII 152,004, Champion IV 612.3k,", "", "EPIC");
        var block = EnchantBlock.find(lore, Map.of("legacy", 3, "compact", 7, "champion", 4)).orElseThrow();
        assertTrue(block.packed());
        assertEquals("legacy", block.entries().getFirst().id());
        assertEquals("152,004", block.entries().get(1).count());
        assertEquals("612.3k", block.entries().getLast().count());
        var ambiguous = EnchantBlock.find(lore, Map.of("a", 3, "b", 3, "compact", 7, "champion", 4)).orElseThrow();
        assertEquals("", ambiguous.entries().getFirst().id());
        assertEquals(3, ambiguous.entries().size());
    }

    @Test
    void lootingAndProsecuteAreFoundUnderTheirItemKeys() {
        var block = EnchantBlock.find(List.of("Looting VI, Prosecute VI, Smite VI", "", "EPIC"),
                Map.of("looting_new", 6, "PROSECUTE", 6, "smite", 6)).orElseThrow();
        assertEquals(List.of("looting_new", "PROSECUTE", "smite"),
                block.entries().stream().map(EnchantBlock.Entry::id).toList());
    }

    @Test
    void boundariesAndPatterns() {
        for (var pattern : List.of(EnchantBlock.LINE, EnchantBlock.ENTRY)) {
            for (String sample : pattern.examples()) assertTrue(pattern.compiled().matcher(sample).matches(), sample);
            for (String bad : List.of("Deals +50% damage to Withers.", "Strength: +100", "Gear Score: 512",
                    "Mana Cost: 250", "RIGHT CLICK to use", "")) {
                assertFalse(pattern.compiled().matcher(bad).matches(), bad);
            }
        }
        var data = Map.of("sharpness", 5);
        assertTrue(EnchantBlock.find(List.of("Sharpness V", "EPIC"), data).isEmpty());
        assertTrue(EnchantBlock.find(List.of("Sharpness V", "", "EPIC"), Map.of()).isEmpty());
        assertTrue(EnchantBlock.find(List.of("Ability II", "", "EPIC"), data).isEmpty());
        var longBlock = new ArrayList<>(Collections.nCopies(61, "Sharpness V"));
        longBlock.addAll(List.of("", "EPIC"));
        assertTrue(EnchantBlock.find(longBlock, data).isEmpty());
    }
}
