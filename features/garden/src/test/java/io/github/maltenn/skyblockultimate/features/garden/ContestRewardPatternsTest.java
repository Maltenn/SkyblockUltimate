package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.ContestRewardPatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContestRewardPatternsTest {
    @Test void wholeLinesAndSpacing() {
        for (var pattern : ALL) {
            for (var text : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(text).matches(), text);
                if (!CHAT.contains(pattern)) {
                    assertTrue(pattern.compiled().matcher(text.replace(" ", "  ")).matches(), text);
                } else if (text.startsWith(" ")) {
                    for (var other : CHAT) {
                        assertEquals(pattern == other, other.compiled().matcher(text.strip()).matches(), text);
                    }
                    assertTrue(pattern.compiled().matcher(text + "  ").matches());
                } else {
                    assertFalse(pattern.compiled().matcher(text + " more").matches());
                }
            }
        }
    }

    @Test void pagesDatesAndBrackets() {
        var title = TITLE.compiled().matcher("(2/3) Your Contests");
        assertTrue(title.matches());
        assertEquals("2", title.group("page"));
        assertEquals("3", title.group("pages"));
        assertEquals(new ContestRead.Page(1, 1), ContestRead.page("Your Contests").orElseThrow());
        for (var bad : List.of("Jacob's Farming Contests", "Your Contests 2", "Contests", "(3/2) Your Contests")) {
            assertTrue(ContestRead.page(bad).isEmpty());
        }
        for (var day : List.of("1st", "2nd", "3rd", "11th", "31st")) {
            for (var month : List.of("Spring", "Early Spring")) {
                var date = DATE.compiled().matcher(month + " " + day + ", Year 494");
                assertTrue(date.matches());
                assertEquals(month, date.group("season"));
            }
        }
        for (var b : ContestRead.Bracket.values()) {
            assertTrue(PLACED.compiled().matcher("You placed in the " + b + " bracket!").matches());
        }
        assertFalse(PLACED.compiled().matcher("You placed in the bracket!").matches());
    }

    @Test void fortuneGlyphs() {
        for (var icon : List.of("", "☘", " ☘", "\uE051", " \uE01A")) {
            var match = BEST_FORTUNE.compiled().matcher(BEST_FORTUNE.examples().getFirst()
                    .replace("46.69", "46.69" + icon));
            assertTrue(match.matches());
            assertEquals("Potato", match.group("crop"));
        }
    }
}
