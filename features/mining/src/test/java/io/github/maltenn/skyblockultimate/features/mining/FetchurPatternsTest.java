package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class FetchurPatternsTest {
    @Test
    void wholeRiddleWithOptionalPunctuation() {
        var pattern = FetchurPatterns.RIDDLE;
        assertEquals(13, pattern.examples().size());
        for (String example : pattern.examples()) {
            String raw = example.substring("[NPC] Fetchur: ".length());
            for (String clue : List.of(raw, raw.replace("its ", "it's ").replace("theyre ", "they're "))) {
                for (String punctuation : List.of("", ".", "!")) {
                    var match = pattern.compiled().matcher("[NPC] Fetchur: " + clue + punctuation);
                    assertTrue(match.matches());
                    assertEquals(clue, match.group("riddle"));
                }
            }
        }
    }

    @Test
    void onlyFetchursOwnLines() {
        String thanks = "[NPC] Fetchur: thanks thats probably what i needed";
        String tomorrow = "[NPC] Fetchur: come back another time, maybe tmrw";
        for (String line : List.of(thanks, tomorrow, "[NPC] Fetchur: hello", "[NPC] Fetchurr: its a hint",
                "Party > [MVP+] someone: [NPC] Fetchur: its a hint", "[NPC] Fetchur: its a hint")) {
            assertEquals(line.equals("[NPC] Fetchur: its a hint"), FetchurPatterns.RIDDLE.compiled().matcher(line).matches());
            assertEquals(line.equals(thanks), FetchurPatterns.THANKS.compiled().matcher(line).matches());
            assertEquals(line.equals(tomorrow), FetchurPatterns.TOMORROW.compiled().matcher(line).matches());
        }
    }
}
