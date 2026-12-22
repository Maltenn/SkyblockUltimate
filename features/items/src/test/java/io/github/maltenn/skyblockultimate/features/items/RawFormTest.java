package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;

class RawFormTest {
    @Test
    void compactedItemsLeadBackToOneMaterial() {
        var recipes = new RecipeRegistry(Runnable::run);
        recipes.loadBundled();
        assertEquals(new RawForm("COBBLESTONE", 160), RawForm.of(recipes, "ENCHANTED_COBBLESTONE"));
        assertEquals(new RawForm("COBBLESTONE", 1), RawForm.of(recipes, "COBBLESTONE"));
        assertEquals(160, RawForm.of(recipes, "ENCHANTED_IRON").per(RawForm.of(recipes, "IRON_INGOT")).orElseThrow());
        assertEquals(25600, RawForm.of(recipes, "ENCHANTED_DIAMOND_BLOCK").per(RawForm.of(recipes, "DIAMOND")).orElseThrow());
        assertTrue(RawForm.of(recipes, "DIAMOND").per(RawForm.of(recipes, "COAL")).isEmpty());
        assertEquals(1, RawForm.of(recipes, "SLIME_BALL").units());
        // Every product a minion makes is known, and none runs in a circle.
        for (var minion : MinionTable.names()) {
            assertTrue(List.of(1.0, 9.0, 4.0).contains(RawForm.of(recipes, minion.product()).units()), minion.name());
        }
    }
}
