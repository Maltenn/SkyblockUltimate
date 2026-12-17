package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class OrderPatterns {
    /** Source: Skyblocker OrderTerminal.java; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.dungeon.terminal_order",
            "Click in order!? ?", "Click in order!", "Click in order ");
    static final List<TextPattern> ALL = List.of(TITLE);

    private OrderPatterns() {}
}
