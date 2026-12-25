package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.world.ButtonCatalog.Button;
import java.util.HashSet;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ButtonBookTest {
    private final ButtonBook book = new ButtonBook();

    private static Button b(int index) { return ButtonCatalog.BUNDLED.get(index - 1); }

    @Test
    void catalogue() {
        assertEquals(56, ButtonCatalog.BUNDLED.size());
        assertEquals(14, ButtonCatalog.STANDS.size());
        for (var stand : ButtonCatalog.STANDS) {
            assertEquals(4, stand.buttons().size());
            for (var button : stand.buttons())
                assertTrue(stand.distance(button.block().add(.5, 0, .5)) < 13, button.toString());
        }
        assertEquals(1, RiftButtons.SOUL.size());
        assertTrue(ButtonCatalog.parse("1,House,1,2,3,4,5,6,WIKI,").isEmpty(), "a short list would lose the numbers");
        assertTrue(ButtonCatalog.parse("1,House,1,2,x,4,5,6,WIKI,").isEmpty());
    }

    @Test
    void quickClicksAreCountedInTurn() {
        book.click(b(1), 0);
        book.click(b(2), 100);
        book.click(b(3), 200);
        assertTrue(book.hit(b(3)), "a click counts at once");
        assertEquals(1, book.line(1, 56));
        assertEquals(2, book.line(2, 56));
        assertTrue(book.hit(b(3)));
        assertFalse(book.settle(1000));
        assertEquals(3, book.line(3, 56));
        assertEquals("1,2,3", book.places());
        assertEquals(0, book.unknown());
        assertFalse(book.hit(b(4)));
    }

    @Test
    void aClickWithoutALineWasHitBefore() {
        assertEquals(0, book.line(5, 56));
        assertEquals(5, book.unknown());
        book.click(b(7), 0);
        assertTrue(book.settle(3001));
        assertTrue(book.hit(b(7)));
        assertEquals(4, book.unknown());
    }

    @Test
    void aWrongGuessGoesBeforeTheRest() {
        book.click(b(1), 0);
        book.line(1, 56);
        book.click(b(2), 10);
        book.settle(5000);
        book.click(b(3), 6000);
        book.line(2, 56);
        assertEquals("1,3", book.places());
        assertFalse(book.hit(b(2)));
    }

    @Test
    void theGameStartsOver() {
        for (int i = 1; i <= 10; i++) {
            book.click(b(i), i);
            book.line(i, 56);
        }
        book.click(b(20), 100);
        assertEquals(20, book.line(1, 56));
        assertEquals("20", book.places());
        book.all(56);
        assertTrue(book.done());
        assertTrue(book.hit(b(40)));
        book.click(b(21), 200);
        book.line(1, 56);
        assertFalse(book.done());
        assertEquals("", book.places(), "done took no click, so this line has no button");
    }

    @Test
    void shotsOnlyWhileOneIsUnknown() {
        assertFalse(book.shot(b(1)));
        book.line(1, 56);
        assertTrue(book.shot(b(1)));
        assertFalse(book.shot(b(2)));
        assertFalse(book.shot(b(1)));
    }

    @Test
    void savesAndSurvivesDamage() {
        book.click(b(3), 0);
        book.line(4, 56);
        var again = ButtonBook.restore(Optional.of(book.places()), Optional.of(book.counted()));
        assertTrue(again.hit(b(3)));
        assertEquals(3, again.unknown());
        for (String bad : new String[] {"", "4", "x/56", "9/5", "1/0", "1/2/3"})
            assertEquals(0, ButtonBook.restore(Optional.of("3"), Optional.of(bad)).count(), bad);
        for (String bad : new String[] {"0", "57", "a"}) {
            var damaged = ButtonBook.restore(Optional.of(bad), Optional.of("4/56"));
            assertEquals(0, damaged.count(), bad);
            assertEquals("", damaged.places());
        }
        assertEquals(new HashSet<>(ButtonCatalog.BUNDLED).size(), 56);
    }
}
