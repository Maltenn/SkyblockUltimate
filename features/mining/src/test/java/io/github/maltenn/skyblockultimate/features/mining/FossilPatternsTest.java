package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class FossilPatternsTest {
    @Test
    void examplesAndNearMisses() {
        for (var pattern : FossilPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(matches(pattern, example));
        }
        assertTrue(matches(FossilPatterns.EMPTY, "You didn’t find anything. Maybe next time!"));
        for (String title : List.of("Fossil Dust Exchange", "Chisel Gemstone Guide", "Fossil Excavator Progress")) {
            assertFalse(matches(FossilPatterns.MENU, title));
        }
        assertFalse(matches(FossilPatterns.DONE, "EXCAVATOR! You found a Suspicious Scrap!"));
        assertFalse(matches(FossilPatterns.DONE, "  CORPSE LOOT!"));
    }

    @Test
    void numericGroups() {
        for (String n : List.of("3", "18")) {
            var m = FossilPatterns.CHARGES.compiled().matcher("Chisel Charges Remaining: " + n);
            assertTrue(m.matches());
            assertEquals(n, m.group("charges"));
        }
        for (String p : List.of("8.3", "100.0")) {
            var m = FossilPatterns.PROGRESS.compiled().matcher("Fossil Excavation Progress: " + p + "%");
            assertTrue(m.matches());
            assertEquals(p, m.group("percent"));
        }
    }

    @Test
    void sharedBlockSyntax() {
        // SkyHanni's Tusk example followed by our amount and book variants.
        for (String item : List.of("Tusk Fossil", "Fossil Dust x12", "Glacite Powder x400",
                "Enchanted Book (Fortune IV)")) {
            assertTrue(matches(NucleusProfitPatterns.REWARD, "    " + item));
        }
        assertTrue(matches(ChestPatterns.END, "▬".repeat(64)));
    }

    private boolean matches(TextPattern pattern, String text) {
        return pattern.compiled().matcher(text).matches();
    }
}
