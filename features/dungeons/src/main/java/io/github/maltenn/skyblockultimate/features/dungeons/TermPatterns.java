package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class TermPatterns {
    /** Source: Odin TerminalTypes.kt; OBSERVED */
    static final TextPattern MELODY = TextPattern.of("menu.dungeon.terminal_melody",
            "Click the button on time!? *", "Click the button on time!", "Click the button on time ");
    static final List<TextPattern> ALL = List.of(MELODY);

    private TermPatterns() {}
}
