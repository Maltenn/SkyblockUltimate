package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class DianaCrownPatterns {
    /** Source: SBO overlays/CrownOfAvarice.kt getCurrentCoins, Skysoft item_list/items.json; OBSERVED */
    static final TextPattern COINS = TextPattern.anchored("lore.diana.crown_coins", "Coins Consumed:",
            "\\h*Coins Consumed:\\h+(?<coins>\\d{1,3}(?:,\\d{3})*|\\d+)\\h*",
            "Coins Consumed: 0", "Coins Consumed: 1,000,000,000", "Coins Consumed: 482,113,950");

    /** Source: SBO diana/guide/GearScan.kt LORE_MAGIC_FIND, Skysoft item_list/items.json; OBSERVED */
    static final TextPattern MAGIC_FIND = TextPattern.anchored("lore.diana.crown_magic_find", "Magic Find",
            "\\h*\\+(?<mf>[0-9]*\\.?[0-9]+)\\S* Magic Find\\h*\\x{e07e}?\\h*",
            "  +0\uE01A Magic Find \uE07E", "  +25\uE01A Magic Find \uE07E",
            "  +0\uE01A Magic Find", "  +25\uE01A Magic Find ", "  +0 Magic Find", "  +25 Magic Find ", "+9✯ Magic Find");

    static final List<TextPattern> ALL = List.of(COINS, MAGIC_FIND);

    private DianaCrownPatterns() {}
}
