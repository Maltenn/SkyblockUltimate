package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.Gem.Type.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class VeinBookTest {
    private final VeinBook book = new VeinBook();

    private VeinBook.Observation see(int x, boolean broken) {
        return book.see(ONYX, new Vec3(x, -10, -4), new Vec3(x + .5, -9.5, -1), broken);
    }

    @Test
    void distinctBlocksAndEyeAnchor() {
        see(-5, false);
        see(-5, false);
        see(-5, false);
        see(-4, false);
        assertTrue(book.known().isEmpty());
        assertFalse(book.changed());
        assertEquals("", book.save());
        assertTrue(see(-3, false).learned());
        var v = book.known().getFirst();
        assertEquals(3, v.blocks());
        assertEquals(new Vec3(-4.5, -9.5, -2.4), v.anchor());
        assertTrue(book.changed());
        book.save();
        assertFalse(see(-4, true).learned());
        assertFalse(book.changed());
    }

    @Test
    void breakConfirmsEvenAnAlreadyAimedBlockAndGemsStaySeparate() {
        see(0, false);
        assertTrue(see(0, true).learned());
        book.see(RUBY, new Vec3(1, -10, -4), new Vec3(1, -8, -4), true);
        assertEquals(2, book.known().size());
    }

    @Test
    void growthAndBridge() {
        see(0, true);
        see(10, true);
        assertEquals(2, book.known().size());
        assertFalse(see(5, false).learned());
        assertEquals(1, book.known().size());
        for (int x : new int[]{15, 20, 23, 24}) see(x, true);
        assertEquals(23, book.known().getFirst().maxX());
        assertEquals(6, book.known().getFirst().blocks());
        assertEquals(2, book.known().size());
    }

    @Test
    void capacity() {
        for (int i = 0; i < 150; i++) see(i * 30, true);
        assertNull(see(5000, true));
        assertEquals(150, book.known().size());
    }

    @Test
    void portableRoundTripAndBadRows() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            see(-5, true);
            see(20, true);
            String saved = book.save();
            assertTrue(saved.contains("-4.5|-9.5|-2.4"));
            String valid = "onyx|0|0|0|0|0|0|0.5|1.6|0.5|1";
            String bad = String.join(";", "short", valid.replace("onyx", "rock"), valid.replace("1.6", "Infinity"),
                    valid.replace("1.6", "NaN"), valid.replaceFirst("0", "1"), valid.replaceFirst("0", "-24"),
                    "onyx|0|-65|0|0|-65|0|0|-65|0|1", "onyx|0|321|0|0|321|0|0|321|0|1",
                    valid.replace("1.6", "9.1"), valid.substring(0, valid.length() - 1) + "0",
                    valid.replace("1.6", "bad"));
            book.load(saved.replace(";", ";" + bad + ";"));
            assertEquals(saved, book.save());
            see(-5, true);
            assertFalse(book.changed());
        } finally {
            Locale.setDefault(previous);
        }
    }
}
