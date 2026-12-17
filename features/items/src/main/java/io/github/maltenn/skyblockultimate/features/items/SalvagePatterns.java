package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SalvagePatterns {
    private SalvagePatterns() {}

    /** Source: Skyblocker SellableItemsHighlighter.java; OBSERVED */
    static final TextPattern OPHELIA = TextPattern.of("menu.ophelia", "Ophelia", "Ophelia");
    /** Source: Skyblocker SellableItemsHighlighter.java; OBSERVED */
    static final TextPattern HEALING_VIII_SPLASH = TextPattern.of("item.healing_viii_splash",
            ".*Healing VIII Splash Potion.*", "Healing VIII Splash Potion");

    static final List<TextPattern> ALL = List.of(OPHELIA, HEALING_VIII_SPLASH);
}
