package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompactPatternsTest {
    private static void rejects(TextPattern pattern, String... lines) {
        for (String line : lines) assertFalse(pattern.compiled().matcher(line).matches(), line);
    }

    @Test
    void splashCapturesOnlyThePlayerAndEffect() {
        var key = CompactPatterns.POTION_SPLASHED_BY;
        for (String line : key.examples()) {
            var match = key.compiled().matcher(line);
            assertTrue(match.matches());
            assertEquals("Alex", match.group("player"));
            assertEquals(line.contains("Candy") ? "Poisoned Candy I" : "Agility IV", match.group("name"));
        }
        rejects(key, "BUFF! You have gained Agility IV!", "[MVP+] Alex: BUFF! You were splashed by Bob with Speed I!");
    }

    @Test
    void bestiaryUsesWholeLines() {
        rejects(CompactPatterns.BESTIARY_TITLE, "BESTIARY MILESTONE 13➡14", "Bestiary", "[NPC] Someone: BESTIARY");
        rejects(CompactPatterns.BESTIARY_BORDER, "▬".repeat(19), "▬▬▬▬ reward");
        var key = CompactPatterns.BESTIARY_MILESTONE;
        var match = key.compiled().matcher("  Milestone 13➡14");
        assertTrue(match.matches());
        assertEquals("13", match.group("from"));
        assertEquals("14", match.group("to"));
        rejects(key, "13➡14 coins and more text", "➡");
        rejects(CompactPatterns.PLAYER_LINE, "  Rewards: XP");
    }

    @Test
    void coinKeysExcludeChatAndAlreadyShortenedAmounts() {
        var amounts = List.of("2,650,000", "650,000", "50,000", "250,303", "8,620,000");
        for (int i = 0; i < amounts.size(); i++) {
            var key = CompactPatterns.COINS.get(i);
            var match = key.compiled().matcher(key.examples().getFirst());
            assertTrue(match.matches());
            assertEquals(amounts.get(i), match.group("amount"));
            rejects(key, "You have withdrawn 10.5k coins! You now have 991.1M coins in your account!",
                    ":typing:  -  ✎...", "Profile ID: 23a8da75-5655-49b2-89e7-31b9d2a7ab7b",
                    "Alex: I sold it for 5,000,000 coins!",
                    "[Bazaar] Sell Offer Setup! 5x Enchanted Melon Block for 250,303 coins. extra",
                    "ALLOWANCE! You earned 50,00 coins!");
        }
    }
}
