package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class MutationPatterns {
    private MutationPatterns() {}

    /** Source: SkyBlockZH Garden_Runtime.json (captured in game): the guide's own line on a plant; OBSERVED */
    static final TextPattern GROUND = TextPattern.anchored("lore.garden.mutation_ground", "Growth Surface",
            "Growth Surface: .+", "Growth Surface: Farmland", "Growth Surface: Sand, Red Sand");
}
