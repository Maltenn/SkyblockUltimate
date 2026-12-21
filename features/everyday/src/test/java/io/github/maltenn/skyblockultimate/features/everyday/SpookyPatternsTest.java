package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SpookyPatternsTest {
    private static TextMatch match(TextPattern pattern, String line) {
        var matcher = pattern.compiled().matcher(line);
        assertTrue(matcher.matches(), line);
        return new TextMatch(pattern, line, matcher);
    }

    @Test
    void wholeLines() {
        for (var pattern : SpookyPatterns.ALL) {
            for (String line : pattern.examples()) match(pattern, line);
        }
        var chest = SpookyPatterns.CHEST;
        assertEquals("trick", SpookyPatterns.kind(match(chest, "  " + chest.examples().getFirst() + " Click")));
        assertEquals("party", SpookyPatterns.kind(match(chest, chest.examples().getLast())));
        assertEquals("party", SpookyPatterns.kind(match(chest, "SPOOKY! A Party Chest has appeared!")));
        for (String line : List.of("HOPPITY'S HUNT A Chocolate Dinner Egg has appeared!",
                "SPOOKY FESTIVAL A Bat Piñata has appeared! It's dropping candies!",
                "[MVP+] Name: SPOOKY! A Trick or Treat Chest has appeared!")) {
            assertFalse(chest.compiled().matcher(line).matches());
        }
    }

    @Test
    void countdown() {
        var festival = SpookyPatterns.FESTIVAL;
        Map.of("50:54", 3054L, "0:07", 7L, "54", 54L, "1:00:00", 3600L).forEach((time, seconds) ->
                assertEquals(seconds, SpookyPatterns.seconds(match(festival, "Spooky Festival " + time).group("time"))));
        assertFalse(festival.compiled().matcher("Fishing Festival 50:54").matches());
        assertFalse(festival.compiled().matcher("Next Spooky Festival 50:54").matches());
    }

    @Test
    void separateCandyForms() {
        var footer = SpookyPatterns.CANDY.examples().getFirst();
        var result = SpookyPatterns.RESULT.examples().getFirst();
        assertFalse(SpookyPatterns.CANDY.compiled().matcher(result).matches());
        assertFalse(SpookyPatterns.RESULT.compiled().matcher(footer).matches());
        assertEquals(new SpookyPatterns.Candy(1, 0, 1), SpookyPatterns.candy(List.of(footer)));
        assertEquals(new SpookyPatterns.Candy(1234, 1000, 6234),
                SpookyPatterns.candy(List.of(" Your Candy:", "1,234 Green, 1,000 Purple (6,234 pts.) ")));
        assertEquals(4036, match(SpookyPatterns.RESULT, result.strip()).number("candy"));
        assertEquals(1342, match(SpookyPatterns.RESULT, result.replace("#342", "#1,342")).number("position"));
    }
}
