package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class VolcanoBookTest {
    private final VolcanoBook book = new VolcanoBook();

    @Test
    void flickerAndHistory() {
        assertNull(book.read("Very Quiet", false, 0));
        book.gone(1);
        assertNull(book.read("VERY  quiet", false, 30_000));
        book.gone(31_000);
        var first = book.read("Busy", false, 32_000);
        assertEquals(new VolcanoBook.Reading("Very Quiet", false, false, 32_000), first);
        assertEquals(first, book.previous(33_000));
        assertEquals(new VolcanoBook.Reading("Busy", false, true, 1000), book.current(33_000));
        book.gone(34_000);
        assertNull(book.current(64_000));
        assertNull(book.read("Quiet", false, 65_000));
        assertEquals(false, book.current(65_000).sinceKnown());
    }

    @Test
    void bothAnchorsAndReset() {
        book.read("Quiet", false, -1);
        book.read("Erupting", true, 0);
        assertEquals(new VolcanoBook.Window(VolcanoBook.Phase.WAITING, 1), book.window(419_999));
        assertEquals(new VolcanoBook.Window(VolcanoBook.Phase.OPEN, 540_000), book.window(420_000));
        assertEquals(1, book.window(959_999).left());
        assertEquals(VolcanoBook.Window.NONE, book.window(960_000));
        book.reset();
        book.read("Quiet", false, -1);
        book.read("Erupting", true, 0);
        book.read("Quiet", false, 1000);
        book.gone(2000);
        assertNull(book.read("Busy", false, 40_000));
        assertEquals(541_000, book.window(420_000).left());
        assertEquals(1, book.window(960_999).left());
        assertEquals(VolcanoBook.Window.NONE, book.window(961_001));
        book.reset();
        assertNull(book.current(0));
        assertEquals(VolcanoBook.Window.NONE, book.window(420_000));
    }

    @Test
    void joinedDuringEruption() {
        book.read("Erupting", true, 0);
        assertEquals(VolcanoBook.Window.NONE, book.window(1000));
        book.read("Quiet", false, 5000);
        assertEquals(1, book.window(424_999).left());
        assertEquals(540_000, book.window(425_000).left());
        assertEquals(VolcanoBook.Window.NONE, book.window(965_000));
    }
}
