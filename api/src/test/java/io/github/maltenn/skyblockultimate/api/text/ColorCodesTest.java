package io.github.maltenn.skyblockultimate.api.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.ColorCodes.Span;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ColorCodesTest {
    private static Span plain(String text, int rgb) {
        return new Span(text, rgb, false, false, false, false);
    }

    @Test
    void coloursAndStylesFollowTheGame() {
        assertEquals(List.of(plain("Big ", -1), plain("Pear", 0x55ff55)), ColorCodes.parse("Big &aPear"));
        assertEquals(List.of(new Span("A", 0xff5555, true, false, false, false),
                new Span("B", 0xff5555, true, true, false, false), plain("C", 0x55ff55), plain("D", -1)),
                ColorCodes.parse("&c&lA&oB&aC&rD"));
        assertEquals(List.of(plain("Rose", 0xff88cc)), ColorCodes.parse("&#FF88ccRose"));
    }

    @Test
    void aFadeRunsFromTheFirstToTheLastCharacter() {
        assertEquals(List.of(plain("a", 0xff0000), plain("b", 0x800080), plain("c", 0x0000ff), plain("!", -1)),
                ColorCodes.parse("&#ff0000-#0000ffabc&r!"));
        // Three colours meet in the middle; a style inside keeps the fade going.
        var spans = ColorCodes.parse("&#ff0000-#00ff00-#0000ffab&lcde");
        assertEquals(List.of(0xff0000, 0x808000, 0x00ff00, 0x008080, 0x0000ff), spans.stream().map(Span::rgb).toList());
        assertEquals(List.of(false, false, true, true, true), spans.stream().map(Span::bold).toList());
        assertEquals(List.of(plain("x", 0xff0000)), ColorCodes.parse("&#ff0000-#0000ffx"));
        // Characters outside the basic plane stay whole.
        assertEquals(2, ColorCodes.parse("&#ff0000-#0000ff\ud83d\ude00b").size());
    }

    @Test
    void theNearestOfTheGamesColours() {
        assertEquals('6', ColorCodes.nearest(0xffaa00));
        assertEquals('6', ColorCodes.nearest(0xff8800));
        assertEquals('f', ColorCodes.nearest(0xfefefe));
        assertEquals('0', ColorCodes.nearest(0x101010));
    }

    @Test
    void whatIsNoCodeStaysText() {
        for (String text : List.of("Salt & Vinegar", "a&", "&z", "&#12345", "&#gg0000x", "&k")) {
            assertEquals(text, ColorCodes.parse(text).stream().map(Span::text).collect(Collectors.joining()));
        }
        assertTrue(ColorCodes.parse("&a&l").isEmpty());
        assertTrue(ColorCodes.parse("").isEmpty());
    }
}
