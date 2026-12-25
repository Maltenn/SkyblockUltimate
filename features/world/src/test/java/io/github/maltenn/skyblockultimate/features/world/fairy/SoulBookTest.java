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
