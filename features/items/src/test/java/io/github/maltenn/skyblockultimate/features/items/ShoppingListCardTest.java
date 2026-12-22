package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ShoppingListCardTest {
    @Test void hiddenReadyFilteredAndCut() {
        var f = new ShoppingListPlanTest();
        assertNull(ShoppingListCard.build(f.plan(""), 1, "", ""));
        var plan = f.plan("Bale; Raw");
        assertNull(ShoppingListCard.build(plan, 1, "hub", "dynamic"));
        var card = ShoppingListCard.build(plan, 1, "private_island", "dynamic");
        String text = card.normal().toString();
        assertTrue(text.contains("+1 more"));
        assertFalse(text.contains("Total"));
        assertFalse(text.contains(" · 0"));
        f.held.put("WHEAT", 729L);
        assertNull(ShoppingListCard.build(f.plan("Bale"), 6, "", ""));
    }
}
