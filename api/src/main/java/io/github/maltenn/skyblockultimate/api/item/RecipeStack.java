package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Price key and quantity. Crafting slots are row-major, starting at zero. */
@Experimental
public record RecipeStack(String key, long count, int slot) {
    public RecipeStack {
        if (key.isBlank() || key.equals("SKYBLOCK_COIN") || count <= 0 || slot < 0 || slot > 8)
            throw new IllegalArgumentException("Invalid recipe stack");
    }
}
