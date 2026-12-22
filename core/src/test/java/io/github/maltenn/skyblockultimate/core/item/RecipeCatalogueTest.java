package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RecipeCatalogueTest {
    @Test void independentOfViewer() {
        var recipes = new RecipeRegistry(Runnable::run);
        recipes.loadBundled();
        assertFalse(recipes.available());
        var blocks = recipes.producing("ENCHANTED_DIAMOND_BLOCK");
        assertFalse(blocks.isEmpty());
        recipes.setAvailable(true);
        recipes.viewerKinds(Set.of(RecipeKind.FORGE));
        assertFalse(recipes.visible(RecipeKind.CRAFTING));
        assertTrue(recipes.visible(RecipeKind.FORGE));
        assertSame(blocks, recipes.producing("ENCHANTED_DIAMOND_BLOCK"));
    }
}
