package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PetPicksTest {
    @Test
    void bundled() {
        var list = PetPicks.load();
        assertEquals(0, list.skipped());
        assertEquals(15, list.picks().size());
        for (var pick : list.picks()) {
            assertTrue(pick.type().matches("[A-Z_]+"));
            assertNotNull(pick.tier());
            assertEquals(pick.type().equals("REINDEER") ? 2 : 1, pick.multiplier());
        }
    }

    @Test
    void skipsBrokenEntries() {
        var list = PetPicks.parse("bad\nBEE WRONG\nBEE EPIC NaN\nBEE EPIC 0\nBEE COMMON # ok");
        assertEquals(4, list.skipped());
        assertEquals(1, list.picks().size());
    }
}
