package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.MuseumBook.Status.*;
import static io.github.maltenn.skyblockultimate.features.items.MuseumChainsTest.CHAINS;

class MuseumBookTest {
    @Test void savedStateAndExpiry() {
        var book = new MuseumBook();
        var page = new MuseumMenuRead();
        page.states.put("X", MISSING);
        page.states.put("X_2", PENDING);
        page.done = 12L;
        page.total = 647L;
        book.apply(page, CHAINS, 100);
        var next = MuseumBook.decode(book.encode());
        assertEquals(12L, next.done);
        assertEquals(PENDING, next.status("X_2", 600099));
        assertEquals(UNKNOWN, next.status("X_2", 600100));
        assertEquals(UNKNOWN, MuseumBook.decode("").status("X", 100));
        page.states.put("X", DONATED);
        next.apply(page, CHAINS, 200);
        assertEquals(DONATED, next.status("X", 200));
        assertEquals(MISSING, book.status("X", 200));
    }

    @Test void upgradedItemSuppressesLowerMissingUntilReplaced() {
        var book = new MuseumBook();
        var page = new MuseumMenuRead();
        page.states.put("X", MISSING);
        page.states.put("X_3", DONATED);
        book.apply(page, CHAINS, 1);
        assertTrue(book.covered(CHAINS, 2).contains("X"));
        page.states.put("X_3", MISSING);
        book.apply(page, CHAINS, 3);
        assertTrue(book.covered(CHAINS, 4).isEmpty());
        page.states.put("X", PENDING);
        book.apply(page, CHAINS, 5);
        assertEquals(MISSING, book.status("X", 600005));
    }

    @Test void damagedSavesStartFresh() {
        for (String saved : List.of("", "null", "[]", "{\"seen\":null}", "{\"seen\":{\"X\":null}}", "{\"seen\":{\"X\":{}}}", "bad")) {
            var book = MuseumBook.decode(saved);
            assertTrue(book.observed().isEmpty(), saved);
            assertNull(book.done, saved);
        }
    }

    /** The hub page only has the counters: what is known about single items stays. */
    @Test void aPageWithoutItemsKeepsWhatIsKnown() {
        var book = new MuseumBook();
        var page = new MuseumMenuRead();
        page.category = "Weapons";
        page.done = 12L;
        page.total = 647L;
        page.states.put("X", MISSING);
        book.apply(page, CHAINS, 1);
        book.apply(new MuseumMenuRead(), CHAINS, 2);
        assertEquals(MISSING, book.status("X", 2));
        assertEquals(12L, book.done);
        var donated = new MuseumMenuRead();
        donated.states.put("X", DONATED);
        book.apply(donated, CHAINS, 3);
        assertEquals("Weapons", book.category("X"), "seen in the inventory, still in its category");
    }
}
