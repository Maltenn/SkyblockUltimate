package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SteadyTextTest {
    private static final Object FONT = new Object();
    private static final Object GLYPHS = new Object();
    private static final SteadyText.Look LOOK = new SteadyText.Look(-10, 0, -1, false, 0);
    private static final SteadyText.Look BEHIND = new SteadyText.Look(-10, 0, 0x80ffffff, false, 0x40000000);

    private final SteadyText<Object, Object> text = new SteadyText<>(line -> !"scrambled".equals(line));
    private int placed;

    private Object letters(Object line, Object font, Object glyphs, SteadyText.Look look) {
        return text.letters(line, font, glyphs, look, () -> {
            placed++;
            return new Object();
        });
    }

    private Object letters(Object line, SteadyText.Look look) {
        return letters(line, FONT, GLYPHS, look);
    }

    @Test
    void aLineSeenInTheFrameBeforeIsPlacedOnce() {
        letters("name", LOOK);
        text.frame();
        Object kept = letters("name", LOOK);
        text.frame();
        assertSame(kept, letters("name", LOOK));
        assertEquals(2, placed);
    }

    @Test
    void bothLooksOfALineAreKept() {
        letters("name", LOOK);
        letters("name", BEHIND);
        text.frame();
        Object front = letters("name", LOOK);
        Object behind = letters("name", BEHIND);
        assertNotSame(front, behind);
        assertSame(front, letters("name", LOOK));
        assertSame(behind, letters("name", BEHIND));
        assertNotSame(front, letters("name", new Object(), GLYPHS, LOOK));
    }

    @Test
    void linesAreToldApartByIdentityAndNewOnesAreNotKept() {
        for (int frame = 0; frame < 10; frame++) {
            letters(new String("timer"), LOOK);
            text.frame();
        }
        assertEquals(10, placed);
    }

    @Test
    void scrambledTextIsPlacedEveryTime() {
        for (int frame = 0; frame < 5; frame++) {
            letters("scrambled", LOOK);
            text.frame();
        }
        assertEquals(5, placed);
    }

    @Test
    void newGlyphsEndEverything() {
        letters("name", LOOK);
        text.frame();
        Object kept = letters("name", LOOK);
        assertNotSame(kept, letters("name", FONT, new Object(), LOOK));
    }

    @Test
    void aFadingLineDoesNotPileUpItsOldLooks() {
        for (int frame = 0; frame < 500; frame++) {
            letters("fading", new SteadyText.Look(-10, 0, frame, false, 0));
            text.frame();
        }
        assertTrue(text.size() <= SteadyText.LOOKS, "kept " + text.size());
    }
}
