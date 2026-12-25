package io.github.maltenn.skyblockultimate.features.world.fairy;

import static io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulDataTest.DATA;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SoulBookTest {
    @Test void canonicalProgressAndReset() {
        var book = new SoulBook();
        book.report("hub", new GuideMenuRead.Count(1, 3), 23, DATA);
        assertEquals(1, book.before("hub"));
        assertEquals(0, book.unlisted("hub", DATA));
        assertEquals(0, book.unlisted("the_park", DATA));
        book.report("the_park", new GuideMenuRead.Count(1, 4), 23, DATA);
        assertEquals(4, book.unlisted("the_park", DATA));
        assertEquals(java.util.List.of("hub", "the_park"), book.reported());
        book.reset("the_park");
        assertTrue(book.known("hub").isEmpty());
        book.mark("hub", DATA.on("hub").getFirst(), true);
        assertEquals(2, book.found("hub"));
        book.mark("hub", DATA.on("hub").get(1), false);
        assertEquals(0, book.before("hub"));
        book.report("hub", new GuideMenuRead.Count(3, 3), 24, DATA);
        book.report("jerrys_workshop", new GuideMenuRead.Count(1, 1), 24, DATA);
        assertEquals(3, book.known("hub").size());
        book.report("hub", new GuideMenuRead.Count(1, 3), 25, DATA);
        var restored = SoulBook.decode(book.encode(), DATA);
        assertEquals(book.encode(), restored.encode());
        assertEquals(3, restored.found("hub"));
        assertEquals(4, restored.overall());
        assertFalse(restored.here("hub", 4, 3, 26, DATA), "more than there are: another island's line");
        assertTrue(restored.here("hub", 2, 3, 26, DATA));
        assertFalse(restored.here("hub", 2, 3, 27, DATA), "nothing new");
        restored.reset("hub");
        assertEquals(0, restored.found("hub"));
        assertEquals(1, restored.found("jerrys_workshop"));
    }

    @Test void whatWaitsForTiaNeedsBothMenus() {
        var book = new SoulBook();
        book.report("hub", new GuideMenuRead.Count(3, 3), 1, DATA);
        book.other(9);
        assertFalse(book.tia().ready(), "nobody knows what she has");
        book.handedMore(5);
        assertFalse(book.tia().ready());
        book.handed(5);
        assertEquals(new Tia(7, 5), book.tia());
        assertEquals(12, book.overall());
        assertEquals(book.tia(), SoulBook.decode(book.encode(), DATA).tia());
        book.handedMore(5);
        assertEquals(new Tia(2, 10), book.tia());
        assertFalse(book.tia().ready(), "she takes five at a time");
        var old = SoulBook.decode("{\"tab\":4,\"islands\":{}}", DATA);
        assertEquals(4, old.overall(), "saved before Tia was counted");
        assertEquals(Tia.UNKNOWN, old.tia());
    }

    @Test void whatTiaGives() {
        assertEquals("+10 SkyBlock XP and a backpack slot", new Tia(7, 5).gain());
        assertEquals("+10 SkyBlock XP \u00b7 next backpack slot at 65", new Tia(9, 50).gain());
        assertEquals("+40 SkyBlock XP and 3 backpack slots", new Tia(20, 0).gain());
        assertEquals("+10 SkyBlock XP", new Tia(5, 270).gain(), "all seventeen slots are there from 220");
    }

    @Test void importOnlyCurrentProfileAndKnownCoordinates() {
        String text = """
                {"abc":{"hub":["1,70,0","3,1,2"],"winter":["1,70,2"]},"def":{"hub":["4,70,0"]}}
                """;
        var book = new SoulBook();
        assertFalse(book.importProfile(text, "alpha-abc", DATA));
        assertTrue(book.importProfile(text, "abc", DATA));
        assertEquals(2, book.overall());
        assertEquals(1, book.found("hub"));
        assertFalse(book.importProfile("{", "abc", DATA));
        assertEquals(0, new SoulBook().overall());
    }
}
