package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import org.junit.jupiter.api.Test;

class LineMatchTest {
    private static final TextPattern PLAIN = TextPattern.anchored("test.world.line_match", "Magic Find",
            "\\+(?<amount>\\d+) Magic Find", "+5 Magic Find");

    @Test void aLineMatchesAsAWhole() {
        assertEquals("5", LineMatch.of(PLAIN, "+5 Magic Find").group("amount"));
        assertNull(LineMatch.of(PLAIN, "+5 Tracking"));
        assertNull(LineMatch.of(PLAIN, "+5 Magic Find today"));
    }

    @Test void aCorrectedExpressionRunsWithoutTheOldLiteral() {
        var corrected = new TextPattern(PLAIN.key(), "\\+(?<amount>\\d+) MF", java.util.List.of("+5 MF"),
                java.util.Optional.empty(), java.util.regex.Pattern.compile("\\+(?<amount>\\d+) MF"));
        assertNotNull(LineMatch.of(corrected, "+5 MF"));
        // What a remote correction leaves behind: the declared wording and literal, another expression.
        var live = new TextPattern(PLAIN.key(), PLAIN.regex(), PLAIN.examples(), PLAIN.anchor(),
                java.util.regex.Pattern.compile("\\+(?<amount>\\d+) (?:MF|Magic Find)"));
        assertEquals("7", LineMatch.of(live, "+7 MF").group("amount"));
    }

    @Test void refusedWarpsAreStillHeard() {
        for (String line : WarpPatterns.LOCKED.examples()) assertNotNull(LineMatch.of(WarpPatterns.LOCKED, line));
        assertNotNull(LineMatch.of(WarpPatterns.LOCKED, "This Warp is Locked!"));
        assertNull(LineMatch.of(WarpPatterns.LOCKED, "Warping..."));
    }

    @Test void coloursWithAndWithoutOpacity() {
        assertEquals(0xFF7AA2F7, ColorCode.of(" #7aa2f7 ", OrderedRoute.COLOR_TARGET));
        assertEquals(0x807AA2F7, ColorCode.of("807AA2F7", OrderedRoute.COLOR_TARGET));
        assertEquals(0xFF66FF99, ColorCode.of("blurry", OrderedRoute.COLOR_TARGET));
    }
}
