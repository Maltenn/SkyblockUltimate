package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.DamageSplash;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import java.util.List;
import java.util.stream.IntStream;

class SplashPaintTest {
    private List<Span> paint(String text, String number, boolean plain) {
        var spans = IntStream.range(0, text.length())
                .mapToObj(i -> new Span(text.substring(i, i + 1), i, i == 5)).toList();
        return SplashPaint.paint(new Tag(1, text, spans), DamageSplash.parse(text).orElseThrow(), number, plain, 1);
    }

    @Test
    void preservesBothEndsAndBold() {
        var result = paint("✧1,234,567✧❤", "1.23M", false);
        assertEquals(List.of(0, 1, 3, 5, 7, 9, 10, 11), result.stream().map(Span::rgb).toList());
        assertTrue(result.get(3).bold());
        assertEquals(new Span("❤", 11, false), result.getLast());
        assertEquals(new Span("1.23M", 1, false), paint("✧1,234,567✧❤", "1.23M", true).get(1));
    }

    @Test
    void mergesAndBounds() {
        var tag = new Tag(1, "1200", List.of(new Span("1200", 7, true)));
        assertEquals(List.of(new Span("1.2k", 7, true)),
                SplashPaint.paint(tag, DamageSplash.parse("1200").orElseThrow(), "1.2k", false, 1));
        String text = "12345678901234567";
        assertEquals(List.of(new Span(text, 0, false)), paint(text, text, false));
    }

    @Test
    void asymmetricCritKeepsOriginalGlyphs() {
        assertEquals("✧1.2k✯✷ﬗ", paint("✧1200✯✷ﬗ", "1.2k", false).stream()
                .map(Span::text).collect(java.util.stream.Collectors.joining()));
    }
}
