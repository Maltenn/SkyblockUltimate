package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LandingBookTest {
    private final WarpList.Warp warp = WarpList.BUNDLED.resolve("castle").orElseThrow();

    @Test
    void confirmationSurvivesReloadAndOneStrayCannotMoveALanding() {
        var book = new LandingBook();
        book.access("castle", LandingBook.Access.LOCKED);
        assertFalse(book.learn(warp, 1, 2, 3));
        assertEquals(1, book.usable("hub").getFirst().seen());
        assertFalse(book.learn(warp, 5, 2, 3));
        assertEquals(2, book.landing("castle").seen());
        assertFalse(book.learn(warp, 30, 2, 3));
        assertEquals(1, book.landing("castle").x());
        var restored = LandingBook.decode(book.encode());
        assertEquals(book.encode(), restored.encode());
        assertTrue(restored.learn(warp, 31, 2, 3));
        assertEquals(30, restored.landing("castle").x());
        assertEquals(2, restored.landing("castle").seen());
    }

    @Test
    void manualOverridesDoNotOverwriteObservationsOrBypassLocks() {
        var book = LandingBook.decode("bad;castle 7 2 3 1;hub x 2 3 4;wiz LOCKED;forge 1 2 3 -1;hub ???");
        book.manual(" castle 4 5 6 ; wiz 1 2 3;hub 2 3;museum 0 x 0;unknown 1 2 3");
        assertEquals(4, book.usable("hub").getFirst().x());
        assertEquals(1, book.usable("hub").size());
        assertTrue(book.usable("dwarven_mines").isEmpty());
        assertEquals(7, LandingBook.decode(book.encode()).landing("castle").x());
        book.manual("");
        assertEquals(7, book.landing("castle").x());
    }
}
