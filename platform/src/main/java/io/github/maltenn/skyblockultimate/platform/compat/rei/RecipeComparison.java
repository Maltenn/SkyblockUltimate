package io.github.maltenn.skyblockultimate.platform.compat.rei;

import io.github.maltenn.skyblockultimate.platform.compat.RecipeStacks;
import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;

/** REI composes global hashes with the existing per-item comparator. */
public final class RecipeComparison implements REICommonPlugin {
    @Override
    public void registerItemComparators(ItemComparatorRegistry registry) {
        registry.registerGlobal((context, stack) -> {
            String key = RecipeStacks.key(stack);
            return key == null ? 0 : key.hashCode();
        });
    }
}
