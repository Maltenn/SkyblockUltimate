package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShoppingListBookTest {
    @Test void canonicalMergeAndUnknown() {
        var f = new ShoppingListPlanTest();
        f.prices.name("BALE", "Big Bale");
        String text = ShoppingListBook.encode("Big Bale:1k, ghost");
        assertEquals("Big Bale:1000; ghost:1", text);
        assertEquals(text, ShoppingListBook.encode(text));
        var book = ShoppingListBook.resolve(text, "BALE:2", f.prices, f.recipes);
        assertEquals(List.of(new ShoppingListBook.Goal("BALE", 1002)), book.goals());
        assertEquals(List.of("No item called \"ghost\""), book.errors());
    }
}
