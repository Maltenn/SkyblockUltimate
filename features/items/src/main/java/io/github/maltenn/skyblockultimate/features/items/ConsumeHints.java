package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Menu examples still need verification on held items. */
final class ConsumeHints {
    private ConsumeHints() {}

    // Examples from Hypixel's item data (skysoft item_list/items.json, NEU repo) and the live recording
    // 2026-12-14-menus.jsonl.gz. Only right-click (use) hints: "Left-click to consume!" (Brine Tonic) and
    // "Click to consume!" (barn skins, a menu click) are not a use the guard sees.
    /** Source: SkyHanni ItemUtilsTest.kt, Hypixel item data (skysoft items.json), 2026-12-14-menus.jsonl.gz; OBSERVED */
    static final TextPattern RIGHT_CLICK = TextPattern.anchored("item.consume.right_click", "ight-click to ",
            "(?:Hold and )?[Rr]ight-click to (?:consume|drink|eat)(?:[!,]|\\b.*)?", "Right-click to consume!",
            "Right-click to drink!", "Right-click to consume", "Hold and right-click to consume,",
            "Right-click to consume and", "Right-click to consume this item and", "Right-click to consume a really nice,");
    /** Source: Hypixel item data (skysoft items.json), 2026-12-14-menus.jsonl.gz; OBSERVED */
    static final TextPattern ON_USE = TextPattern.anchored("item.consume.on_use", "onsumed on use",
            "(?:.* )?[Cc]onsumed on use[.!]?", "Consumed on use", "Consumed on use!",
            "This item is consumed on use.", "die. This item will be consumed on use.");
    /** Source: SkyHanni ItemUtilsTest.kt, 2026-12-14-menus.jsonl.gz; OBSERVED */
    static final TextPattern TAG = TextPattern.anchored("item.consume.tag", "Consumable",
            "Consumable", "Consumable");
    /** Source: SkyHanni ItemUtilsTest.kt ("Consume to unwrap"), Hypixel item data (skysoft items.json),
     * 2026-12-14-menus.jsonl.gz; OBSERVED */
    static final TextPattern PERMANENT = TextPattern.anchored("item.consume.permanent", "onsume ",
            "[Cc]onsume (?:this item )?to .+", "Consume this item to add its", "Consume this item to permanently",
            "consume this item to permanently gain:", "Consume to gain the Cookie Buff for",
            "Consume to unwrap a Century Cake", "Consume to boost your ☯ Fishing");
    static final List<TextPattern> ALL = List.of(RIGHT_CLICK, ON_USE, TAG, PERMANENT);

    static boolean consumable(SkyblockItem item) {
        for (String line : item.lore()) {
            String text = line.strip();
            for (TextPattern hint : ALL) {
                if (text.contains(hint.anchor().orElseThrow()) && hint.compiled().matcher(text).matches()) {
                    return true;
                }
            }
        }
        return false;
    }
}
