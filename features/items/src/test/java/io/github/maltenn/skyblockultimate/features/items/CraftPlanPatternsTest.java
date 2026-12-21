package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.CraftPlanPatterns.*;

import java.util.List;

class CraftPlanPatternsTest {
    @Test
    void examplesAndCounts() {
        for (var pattern : ALL) {
            for (var line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        for (String need : List.of("250k", "1k", "100", "1.2M", "5B", "5,000")) {
            var match = COUNT.compiled().matcher("    176,942/" + need);
            assertTrue(match.matches());
            assertEquals(need, match.group("need"));
            assertEquals("176,942", match.group("have"));
        }
    }

    @Test
    void boundaries() {
        for (String name : List.of("Go Back", "Close", "Recombobulator 3000")) {
            assertFalse(TIER.compiled().matcher(name).matches());
        }
        for (String reward : List.of("  +4 SkyBlock XP", "  Recombobulator 3000", "  Soul Sand Trade",
                "  Crimson Essence x400", "  Recipe", "Rewards:")) {
            assertFalse(RECIPE.compiled().matcher(reward).matches(), reward);
        }
        // Harmless Forge rewards cannot resolve to an unseen crafting recipe.
        assertTrue(RECIPE.compiled().matcher("  Forge Recipe").matches());
    }

    @Test
    void onlyWholeChatLines() {
        var mask = CRAFTED.compiled().matcher("You Supercrafted Bonzo's Mask!");
        assertTrue(mask.matches());
        assertEquals("Bonzo's Mask", mask.group("item"));
        assertNull(mask.group("amount"));
        var book = CRAFTED.compiled().matcher("You Supercrafted Hot-Potato Book x2!");
        assertTrue(book.matches());
        assertEquals("Hot-Potato Book", book.group("item"));
        assertEquals("2", book.group("amount"));
        assertFalse(CRAFTED.compiled().matcher("You Supercrafted").matches());
        assertFalse(CRAFTED.compiled().matcher("[NPC] Bob: You Supercrafted Enchanted Mithril!").matches());
    }
}
