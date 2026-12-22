package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class AxePatterns {
    private AxePatterns() {}

    /** Source: Skysoft ThrowingAxeHelper.kt and item_list/items.json; OBSERVED */
    static final TextPattern ABILITY = TextPattern.of("item.foraging.throwing_axe_ability",
            " *(?:[\\p{Co}\u29BE] +)?Ability: Throwing Axe(?: {1,2}RIGHT CLICK)? *",
            "Ability: Throwing Axe  RIGHT CLICK");
    static final List<TextPattern> ALL = List.of(ABILITY);
}
