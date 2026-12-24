package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.PairBoardTest.show;
import static io.github.maltenn.skyblockultimate.features.items.PairMarks.*;

class PairMarksTest {
    @Test void distinctStates() {
        var b = new PairBoard(SuperpairsTier.UNKNOWN);
        var normal = new Options(true, true, true, false);
        show(b, 14, "?", "?", "?", "?", "?");
        show(b, 10, "Apple", "Apple", "Pear", "+3", "?");
        assertTrue(marks(b, normal, PairWorth.NONE).isEmpty());
        assertEquals(DIM, marks(b, new Options(true, true, true, true), PairWorth.NONE).get(10).highlight().orElseThrow());
        show(b, 10, "?", "?", "?", "?", "?");
        var all = marks(b, normal, PairWorth.NONE);
        assertEquals(PAIR, all.get(11).highlight().orElseThrow());
        assertEquals("A", all.get(10).text().orElseThrow());
        assertEquals(SINGLE, all.get(12).highlight().orElseThrow());
        assertEquals(POWER, all.get(13).highlight().orElseThrow());
        assertFalse(all.containsKey(14));
        show(b, 9, "Apple", "?", "?", "?", "?");
        var off = marks(b, new Options(true, false, true, false), PairWorth.NONE);
        assertEquals(READY, off.get(11).highlight().orElseThrow());
        assertEquals("!", off.get(11).text().orElseThrow());
        assertTrue(off.get(12).text().isEmpty());
        assertTrue(marks(b, new Options(false, false, false, false), PairWorth.NONE).isEmpty());
    }
}
