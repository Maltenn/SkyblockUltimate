package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompactLinesTest {
    private final CompactLines lines = new CompactLines(TextPattern::compiled);

    @Test
    void everyGainKeepsItsNameWithoutTheHint() {
        for (String line : EffectPatterns.GAINED.examples()) {
            var match = EffectPatterns.GAINED.compiled().matcher(line);
            assertTrue(match.matches());
            var spans = lines.potion(line).orElseThrow();
            assertEquals(new Span("Potion ", 0x55FF55, true), spans.getFirst());
            assertEquals(new Span(match.group("name"), 0xFFFFFF, false), spans.get(1));
            assertFalse(spans.toString().contains("TAB"));
        }
        assertEquals(new Span(" · 3m", 0xAAAAAA, false),
                lines.potion("You drank an Agility Potion for 3m!").orElseThrow().getLast());
        var splash = "BUFF! You were splashed by [MVP+] Alex with Agility IV for 3m!";
        assertEquals(new Span(" by Alex", 0xAAAAAA, false), lines.potion(splash).orElseThrow().get(2));
        assertEquals(" · 3m", lines.potion(splash, false).orElseThrow().get(2).text());
    }

    @Test
    void onlyChangesTheAmountAtOrAboveThreshold() {
        var expected = List.of("2.6M", "650k", "50k", "250.3k", "8.6M");
        for (int i = 0; i < expected.size(); i++) {
            var key = CompactPatterns.COINS.get(i);
            String line = key.examples().getFirst();
            var match = key.compiled().matcher(line);
            assertTrue(match.matches());
            var spans = lines.coins(line, 10000).orElseThrow();
            assertEquals(new Span(expected.get(i), 0xFFAA00, false), spans.get(1));
            assertEquals(line, spans.getFirst().text() + match.group("amount") + spans.getLast().text());
        }
        assertTrue(lines.coins("ALLOWANCE! You earned 50,000 coins!", 100000).isEmpty());
        assertTrue(lines.coins("ALLOWANCE! You earned 10000.0 coins!", 10000).isPresent());
    }
}
