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

    @Test void aPartToFillIn() {
        var book = new AliasBook(true, "ah2 ahs {text}\nmid warp {text} now", "");
        assertEquals("backpack 18", book.lookup("18", "", "hub").orElseThrow());
        assertEquals("backpack 3", book.lookup("B", " 3 ", "hub").orElseThrow());
        assertEquals("enderchest 2", book.lookup("e", " 2", "hub").orElseThrow());
        assertEquals("ahs Aspect of the End", book.lookup("ah2", " Aspect of the End", "hub").orElseThrow());
        assertEquals("warp {text} now", book.lookup("mid", " {text}", "hub").orElseThrow(), "what was typed is not filled in again");
        for (String rest : new String[] {"", " ", " x", " 3 4", " -3", " 1234567890"}) {
            assertTrue(book.lookup("b", rest, "hub").isEmpty(), rest);
        }
        assertTrue(book.lookup("ah2", " ", "hub").isEmpty());
        assertTrue(book.lookup("18", " 2", "hub").isEmpty());
        assertTrue(book.lookup("{number}", "", "hub").isEmpty());
        assertTrue(new AliasBook(true, "", "{number}").lookup("18", "", "hub").isEmpty());
        assertEquals("enderchest 4", new AliasBook(false, "{number} enderchest {number}", "").lookup("4", "", "hub").orElseThrow());
        assertTrue(new AliasBook(false, "", "").lookup("18", "", "hub").isEmpty());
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
