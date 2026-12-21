package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.ShopRead.*;
import static org.junit.jupiter.api.Assertions.*;

class ShopBookTest {
    @Test void pages() {
        var book = new ShopBook();
        var e = new ShopBook.Entry("ID", "Item", 1, Unit.BRASS, 5, 2.4,
                List.of(new Material("Name", Optional.empty(), 3)), true);
        String page = "Farming Essentials";
        book.put(Kind.SKYMART, page, List.of(e), 1);
        book.put(Kind.SKYMART, page, Collections.nCopies(65, e), 2);
        assertEquals(1, book.all().size());
        var sheet = book.all().get("skymart.farming_essentials");
        assertEquals(60, sheet.entries().size());
        assertEquals(2, sheet.seen());
        String text = sheet.encode();
        assertEquals(sheet, ShopBook.decode(text).orElseThrow());
        for (String bad : List.of("", "bad!", text.substring(0, text.length() - 4))) assertTrue(ShopBook.decode(bad).isEmpty());
        for (int i = 0; i < 14; i++) book.put(Kind.SKYMART, "Page " + i, List.of(e), i);
        assertEquals(12, book.all().size());
        assertFalse(book.all().containsValue(sheet));
    }
}
