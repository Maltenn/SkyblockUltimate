package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.EnderNodePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class EnderNodePatternsTest {
    static TextMatch match(String line) {
        var matcher = FOUND.compiled().matcher(line);
        assertTrue(matcher.matches(), line);
        return new TextMatch(FOUND, line, matcher.toMatchResult());
    }

    @Test
    void wholeLines() {
        FOUND.examples().forEach(EnderNodePatternsTest::match);
        assertNull(match("ENDER NODE! You found Enchanted Obsidian!").group("amount"));
        var several = match("ENDER NODE! You found 5x Enchanted Ender Pearl!");
        assertEquals("5", several.group("amount"));
        assertEquals("Enchanted Ender Pearl", several.group("item"));
        assertEquals("1,000", match("\uE001 ENDER NODE! You found 1,000x X!").group("amount"));
        assertEquals("◆ Magical Rune I", match("ENDER NODE! You found ◆ Magical Rune I!").group("item"));
        for (String line : List.of("RARE DROP! Enchanted Obsidian", "You found Enchanted Obsidian!",
                "ENDER NODE!", "[NPC] Someone: ENDER NODE! You found X!", "ENDER NODE! You found !",
                "ENDER NODE! You found " + "x".repeat(81) + "!")) {
            assertFalse(FOUND.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void observed() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni EnderNodeTracker.kt", ALL.toArray(TextPattern[]::new));
        assertEquals(ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            entry.declared().examples().forEach(line -> assertTrue(catalog.compiled(entry.declared()).matcher(line).matches()));
        }
    }
}
