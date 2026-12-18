package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PuzzlerPatternsTest {
    @Test
    void onlyTheExactNpcClueMatches() {
        String arrows = "◀▲◀▲▲▶▶◀▲▼";
        String clue = "[NPC] Puzzler: " + arrows;
        var pattern = PuzzlerPatterns.CLUE.compiled();
        var match = pattern.matcher(clue);
        assertTrue(match.matches());
        assertEquals(arrows, match.group("arrows"));
        for (String other : List.of(clue.substring(0, clue.length() - 1), clue + "▲",
                "[NPC] Puzzler: ◀▲◀▲▲x▶◀▲▼", clue.replace('◀', '←'),
                "[NPC] Fetchur: " + arrows, "[MVP+] Someone: " + clue,
                "[NPC] Puzzler: Nice! Here, have some Mithril Powder!")) {
            assertFalse(pattern.matcher(other).matches(), other);
        }
    }
}
