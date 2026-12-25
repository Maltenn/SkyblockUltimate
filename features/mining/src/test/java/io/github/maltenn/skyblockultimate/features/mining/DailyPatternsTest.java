package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DailyPatternsTest {
    @Test
    void examples() {
        for (var pattern : DailyPatterns.ALL) {
            for (var example : pattern.examples()) {
                var match = pattern.compiled().matcher(example);
                assertTrue(match.matches(), example);
                if (pattern == DailyPatterns.ATTENDED) {
                    assertEquals(example.contains("8 meetings") ? "8" : "4", match.group("count"));
                    assertTrue(pattern.compiled().matcher(example.replace("You’ve", "You've")
                            .replace("here's", "here’s")).matches());
                }
                if (pattern == DailyPatterns.REMAINING) {
                    if (example.endsWith("FULL")) assertEquals("FULL", match.group("full"));
                    else assertEquals("80", match.group("left"));
                }
                if (pattern == DailyPatterns.YOURS) assertEquals("70", match.group("yours"));
            }
        }
    }

    @Test
    void rejectsLookalikes() {
        for (String line : new String[]{"Party > [MVP+] Someone: You have received a King Talisman!",
                "[MVP+] Someone: [NPC] Don Expresso: I DON'T FEEL SO GOOD...", "Commissions Milestones",
                "Your Commissions", "Royal Mines", "Royal Quarters", "Remaining: 80 Mithril", "Your Mithril: 70", "Tickets: many", "[MVP+] Someone: Tickets: 8 (17.4%)",
                "[NPC] Dalir: You’ve now attended 8 meetings of the Cult of the Fallen Star!"}) {
            for (var pattern : DailyPatterns.ALL) assertFalse(pattern.compiled().matcher(line).matches(), line);
        }
    }
}
