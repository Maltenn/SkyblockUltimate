package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

class TimiteBookTest {
    @Test
    void ingredientsAndPrice() {
        var book = new TimiteBook(64, 64, 32, 0);
        assertEquals(2, book.highlite());
        assertEquals(1, new TimiteBook(64, 63, 32, 0).highlite());
        assertEquals(0, new TimiteBook(31, 64, 32, 0).highlite());
        assertEquals(0, new TimiteBook(64, 64, 15, 0).highlite());
        assertEquals(200, TimiteBook.value(2, OptionalDouble.of(100), 0));
        assertEquals(230, TimiteBook.value(2, OptionalDouble.of(100), 15), .001);
        assertEquals(0, TimiteBook.value(2, OptionalDouble.empty(), 15));
    }

    @Test
    void recentLocalBreakOnly() {
        var broken = new BlockBroken(TIMITE_BLOCK, new Vec3(0, 0, 0), 100);
        var item = new ItemGained("TIMITE", "TIMITE", "", 1);
        assertFalse(TimiteBook.accepts(null, item, 100));
        assertFalse(TimiteBook.accepts(broken, item, 99));
        assertTrue(TimiteBook.accepts(broken, item, 2100));
        assertFalse(TimiteBook.accepts(broken, item, 2600));
        assertFalse(TimiteBook.accepts(broken, new ItemGained("TIMITE", "", "", 0), 100));
        assertFalse(TimiteBook.accepts(broken, new ItemGained("OTHER", "", "", 1), 100));
    }
}
