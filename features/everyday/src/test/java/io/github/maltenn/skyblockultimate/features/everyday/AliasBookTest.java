package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AliasBookTest {
    @Test void bareOnlyAndIslandExceptions() {
        var book = new AliasBook(true, "", "");
        assertEquals("warp crypt", book.lookup("CrYpt", "", "hub").orElseThrow());
        assertTrue(book.lookup("crypt", "now", "hub").isEmpty());
        assertTrue(book.lookup("end", "3", "garden").isEmpty());
        assertTrue(book.lookup("jerry", "", "dynamic").isEmpty());
        assertFalse(book.names("dynamic").containsKey("jerry"));
        assertEquals("warp jerry", book.names("garden").get("jerry"));
        for (String name : "warp sbu hub is travel tp trade p msg cc plottp warpforge".split(" ")) {
            assertTrue(new AliasBook(true, name + " warp garden", "").lookup(name, "", "hub").isEmpty());
        }
    }

    @Test void overridesOffAndDamage() {
        var book = new AliasBook(true, "crypt Warp Home\njerry warp home", "garden");
        assertEquals("Warp Home", book.lookup("crypt", "", "hub").orElseThrow());
        assertFalse(book.names("dynamic").containsKey("jerry"));
        assertFalse(book.names("hub").containsKey("garden"));
        assertTrue(book.lookup("garden", "", "hub").isEmpty());
        assertEquals(1, new AliasBook(false, "zz warp crypt", "").names("hub").size());
    }

    /** The next change saves the list as it was read, so one bad line must not take the others along. */
    @Test void aDamagedOrNowReservedLineCostsOnlyItself() {
        assertEquals(java.util.Map.of("zz", "warp crypt", "yy", "warp home"),
                AliasBook.custom("zz warp crypt\nbroken\nhub warp garden\nxx a;b\nzz warp end\n\nyy warp home"));
        assertEquals("zz warp crypt\nyy warp home",
                AliasCommand.run("zz warp crypt\nbroken", "", "add yy warp home").custom());
    }
}
