package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SaverPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class SaverPatternsTest {
    @Test
    void uniqueExamplesAndNoChatCopies() {
        var patterns = List.of(BONZO, SPIRIT, PHOENIX, REMNANT, COOLDOWN);
        for (var pattern : patterns) {
            for (String example : pattern.examples()) {
                for (var candidate : patterns) {
                    assertEquals(candidate == pattern, candidate.compiled().matcher(example).matches(), example);
                }
                for (String prefix : List.of("Party > [MVP+] Someone: ", "Guild > ", "Co-op > ",
                        "From Bob: ", "To Bob: ", "[BOSS] Bonzo: ")) {
                    assertFalse(pattern.compiled().matcher(prefix + example).find());
                }
            }
            for (String negative : List.of("Party > [MVP+] Someone: Bonzo Mask procced!",
                    "[BOSS] Bonzo: Take this!", "You died and became a ghost!")) {
                assertFalse(pattern.compiled().matcher(negative).find());
            }
        }
        var match = COOLDOWN.compiled().matcher("cooldown: 42s");
        assertTrue(match.matches());
        assertEquals("42", match.group("seconds"));
    }
}
