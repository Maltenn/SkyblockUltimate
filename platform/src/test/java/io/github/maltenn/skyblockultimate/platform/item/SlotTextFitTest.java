package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

class SlotTextFitTest {
    /** The vanilla font's common width: 5 px glyphs plus 1 px spacing; '.' is 2 px. */
    private static final ToIntFunction<String> FONT = s -> s.chars().map(c -> c == '.' ? 2 : 6).sum();

    @Test
    void shortLabelsKeepFullSize() {
        for (String initials : List.of("TB", "ES", "LC", "MR", "TX", "WW")) {
            assertEquals(new SlotTextFit(initials, 1f), SlotTextFit.of(initials, FONT));
        }
        assertEquals(new SlotTextFit("57", 1f), SlotTextFit.of("57", FONT));
    }

    @Test
    void auctionLabelsShrinkIntoTheSlot() {
        for (String label : List.of("+45%", "2.3x", "999+", "57x", "-100")) {
            SlotTextFit fit = SlotTextFit.of(label, FONT);
            assertEquals(label, fit.text());
            assertTrue(fit.width(FONT) <= SlotTextFit.SLOT + 0.001f, label + " " + fit);
        }
        assertEquals(16f / 24, SlotTextFit.of("999+", FONT).scale(), 1e-6);
    }

    @Test
    void veryLongLabelsAreCutAtHalfSize() {
        SlotTextFit fit = SlotTextFit.of("909896x", FONT);
        assertEquals(SlotTextFit.MIN_SCALE, fit.scale());
        assertTrue(fit.width(FONT) <= SlotTextFit.SLOT, fit.toString());
        assertTrue("909896x".startsWith(fit.text()), fit.toString());
        assertEquals("90989", fit.text());
    }
}
