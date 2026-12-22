package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Element;

class CakeMarksTest {
    @Test void yearsStayVisible() {
        var menu = new Menu("auctions_browser", "", Optional.empty(), 54,
                List.of(CakeReadTest.slot(1, null), CakeReadTest.slot(2, "NEW_YEAR_CAKE")));
        var owned = CakeYears.decode("1");
        var page = CakeMarks.build(menu, owned, true, false);
        assertEquals(Set.of(2), page.marks().keySet());
        var mark = page.marks().get(2);
        assertEquals(0x403adf86, mark.highlight().orElseThrow());
        assertEquals(0xFFFFFF, mark.textRgb());
        assertEquals("2", mark.text().orElseThrow());
        var pink = CakeMarks.build(menu, owned, false, true).marks().get(1);
        assertEquals(0x60F7768E, pink.highlight().orElseThrow());
        assertEquals("1", pink.text().orElseThrow());
        assertTrue(CakeMarks.build(menu, CakeYears.EMPTY, true, true).marks().isEmpty());
        assertTrue(CakeMarks.build(menu, owned, false, false).marks().isEmpty());
        assertSame(Element.EMPTY, CakeMarks.build(menu, CakeYears.decode("1-2"), true, true).panel(false, false));
        var book = new CakeBook();
        book.put("bag", owned);
        assertSame(Element.EMPTY, CakeMarks.bagPanel(book, 1));
    }
}
