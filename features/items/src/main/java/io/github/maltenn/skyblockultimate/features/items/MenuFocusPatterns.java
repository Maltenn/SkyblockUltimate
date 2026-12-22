package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class MenuFocusPatterns {
    /** Source: SkyHanni HideNotClickableItemsFeature.kt and SackApi.kt, SBO DianaState.kt (menu.sack); OBSERVED */
    static final TextPattern SACK_OF_SACKS = TextPattern.of("menu.items.sack_of_sacks",
            "Sack of Sacks", "Sack of Sacks");
    static final List<TextPattern> ALL = List.of(SACK_OF_SACKS);

    private MenuFocusPatterns() {}
}
