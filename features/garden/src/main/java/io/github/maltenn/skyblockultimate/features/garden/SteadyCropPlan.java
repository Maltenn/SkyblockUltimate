package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks.Rule;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.Set;

final class SteadyCropPlan {
    private static final Rule FLOWERS = new Rule(Set.of("sunflower", "rose_bush"), Set.of());
    private static final Rule VARIANTS = new Rule(Set.of(), Set.of("wheat", "carrots", "potatoes", "sugar_cane",
            "nether_wart", "melon", "pumpkin", "carved_pumpkin", "cactus", "cocoa", "red_mushroom",
            "brown_mushroom", "sunflower", "rose_bush"));
    private static final Rule BOTH = new Rule(FLOWERS.centered(), VARIANTS.steady());

    private SteadyCropPlan() {}

    static Rule rule(String island, boolean center, boolean variants) {
        if (!"garden".equals(Islands.id(island))) return Rule.NONE;
        if (center) return variants ? BOTH : FLOWERS;
        return variants ? VARIANTS : Rule.NONE;
    }
}
