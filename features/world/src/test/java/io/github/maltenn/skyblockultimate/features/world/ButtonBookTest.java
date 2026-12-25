package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Pos;
import java.util.List;
import org.junit.jupiter.api.Test;

class ButtonBookTest {
    private final ButtonBook book = new ButtonBook();
    private final List<Pos> first = ButtonSpots.ALL.get(0).buttons(), second = ButtonSpots.ALL.get(1).buttons();

    @Test
    void fourteenPlacesAndTheirLicence() {
        assertEquals(14, ButtonSpots.ALL.size());
        assertEquals(56, ButtonSpots.BUTTONS.size());
        assertEquals(5, ButtonSpots.ALL.stream().map(ButtonSpots.Spot::house).distinct().count());
        for (var spot : ButtonSpots.ALL) for (var b : spot.buttons()) assertTrue(b.center().distanceTo(spot.feet()) < 15, spot + " " + b);
        assertNotNull(ButtonSpots.class.getResource("/data/world/rift_buttons.LICENSE.txt"));
    }

    @Test
    void onlyACountTicksAButton() {
        book.press(first.get(0), true, 0);
        assertFalse(book.done(first.get(0)));
        book.counted(1, 200);
        assertTrue(book.done(first.get(0)));
        // No answer, and the game counts nothing we do not know of.
        book.press(first.get(1), true, 1000);
        book.settle(1000 + ButtonBook.REPLY);
        assertFalse(book.done(first.get(1)));
        // A stone button somewhere else.
        book.press(new Pos(0, 70, 0), true, 5000);
        book.counted(2, 5100);
        assertEquals(1, book.unknown());
    }

    @Test
    void aShotCountsBeforeOrAfterItIsSeen() {
        book.counted(1, 0);
        book.press(first.get(0), false, 400);
        assertTrue(book.done(first.get(0)));
        book.press(first.get(1), false, 2000);
        book.counted(2, 2100);
        assertTrue(book.done(first.get(1)));
        // Somebody else pressed this one: our count is complete.
        book.press(first.get(2), false, 2200);
        book.settle(9000);
        assertFalse(book.done(first.get(2)));
        assertEquals(0, book.unknown());
    }

    @Test
    void goesOnFromWhatTheGameCounts() {
        // Ten were hit before the mod was there.
        book.press(first.get(0), true, 0);
        book.counted(11, 100);
        assertEquals(10, book.unknown());
        assertEquals(3, book.left(ButtonSpots.ALL.get(0)).size());
        // The game says nothing to one of those.
        book.press(second.get(0), true, 5000);
        book.settle(9000);
        assertTrue(book.done(second.get(0)));
        assertEquals(9, book.unknown());
        // A lower number is a new start, also with a button we had ticked.
        book.press(second.get(0), true, 10_000);
        book.counted(1, 10_100);
        assertTrue(book.done(second.get(0)));
        assertFalse(book.done(first.get(0)));
        assertEquals(0, book.unknown());
        // Also when it is as high as ours, for another button.
        book.press(first.get(1), true, 10_500);
        book.counted(1, 10_600);
        assertTrue(book.done(first.get(1)));
        assertFalse(book.done(second.get(0)));
        book.counted(56, 11_000);
        assertTrue(book.complete() && book.done(first.get(0)));
        assertEquals(0, book.unknown());
    }
}
