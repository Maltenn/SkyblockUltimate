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
        var book = ShoppingListBook.resolve(text + "; BALE:2", f.prices, f.recipes);
        assertEquals(List.of(new ShoppingListBook.Goal("BALE", 1002)), book.goals());
        assertEquals(List.of("No item called \"ghost\""), book.errors());
    }

    @Test void anAmountOnAListedItemChangesItInPlace() {
        String text = "Big Bale:64; BREAD";
        assertEquals(Optional.of("Big Bale:128; BREAD:1"), ShoppingListBook.resize(text, "BALE", "Big Bale", 128));
        assertEquals(Optional.of("Big Bale:64; BREAD:7"), ShoppingListBook.resize(text, "BREAD", "Bread", 7));
        assertEquals(Optional.empty(), ShoppingListBook.resize(text, "BALE", "Big Bale", 64), "the same again toggles");
        assertEquals(Optional.empty(), ShoppingListBook.resize(text, "WHEAT", "Wheat", 5), "not listed");
        assertEquals(Optional.of("Big Bale:9; BREAD:1"), ShoppingListBook.resize(text + "; BALE:2", "BALE", "Big Bale", 9),
                "listed twice by id and name, it must not ask for 18");
    }
}
