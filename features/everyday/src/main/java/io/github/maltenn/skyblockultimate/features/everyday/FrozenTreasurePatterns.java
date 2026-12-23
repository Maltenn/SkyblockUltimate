package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class FrozenTreasurePatterns {
    // Capture either position once, then consume the same number on the appropriate side.
    private static final String QUANTITY = "(?:(?=(?:.+? x)?(?<amount>[0-9][0-9,]*)(?:x |! *$)))?";

    /** Source: SkyHanni FrozenTreasure.kt event.jerry.frozentreasure.item.*; OBSERVED */
    static final TextPattern FOUND = TextPattern.anchored("chat.frozen_treasure.found", "FROZEN TREASURE!",
            "^ *FROZEN TREASURE! You found (?:an? )?" + QUANTITY
                    + "(?:\\k<amount>x )?(?<item>\\S.*?)(?: x\\k<amount>)?! *$",
            "FROZEN TREASURE! You found White Gift!", "FROZEN TREASURE! You found Enchanted Packed Ice!",
            "FROZEN TREASURE! You found Glowy Chum Bait!", "FROZEN TREASURE! You found Einary's Red Hoodie!");

    /** Source: SkyHanni FrozenTreasureTracker.kt event.jerry.frozentreasure.compact, PowderTracker.kt and Skysoft ProfitDropMessages.kt; OBSERVED */
    static final TextPattern COMPACT = TextPattern.anchored("chat.frozen_treasure.compact", "COMPACT!",
            "^ *COMPACT! You found an? (?<item>\\S.*?)! *$",
            "COMPACT! You found an Enchanted Ice!", "COMPACT! You found an Enchanted Hard Stone!");

    /** A stand wearing somebody's head is decoration. Source: SkyHanni FrozenTreasureHighlighter.kt; OBSERVED */
    static final TextPattern PORTRAIT = TextPattern.of("item.frozen_treasure.portrait", "^.*Head$", "Steve's Head");

    static final List<TextPattern> ALL = List.of(FOUND, COMPACT, PORTRAIT);

    private FrozenTreasurePatterns() {}
}
