package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Menu examples still need verification on held items. */
final class ConsumeHints {
    private ConsumeHints() {}

    /** Source: SkyHanni ItemUtilsTest.kt; OBSERVED */
    static final TextPattern RIGHT_CLICK = TextPattern.anchored("item.consume.right_click", "Right-click",
            "Right-click to (?:consume|drink|eat)!?", "Right-click to consume!", "Right-click to drink!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ON_USE = TextPattern.anchored("item.consume.on_use", "Consumed",
            "Consumed on use[.]?", "Consumed on use");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern TAG = TextPattern.anchored("item.consume.tag", "Consumable",
            "Consumable", "Consumable");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern PERMANENT = TextPattern.anchored("item.consume.permanent", "Consume this item",
            "Consume this item to .+", "Consume this item to add its", "Consume this item to permanently");
    static final List<TextPattern> ALL = List.of(RIGHT_CLICK, ON_USE, TAG, PERMANENT);

    static boolean consumable(SkyblockItem item) {
        for (String line : item.lore()) {
            String text = line.strip();
            for (TextPattern hint : ALL) {
                if (text.startsWith(hint.anchor().orElseThrow()) && hint.compiled().matcher(text).matches()) {
                    return true;
                }
            }
        }
        return false;
    }
}
