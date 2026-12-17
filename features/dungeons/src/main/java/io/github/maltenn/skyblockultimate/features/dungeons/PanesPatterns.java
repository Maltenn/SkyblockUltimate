package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified until a Goldor terminal is recorded. */
final class PanesPatterns {
    static final TextPattern TITLE = TextPattern.of("menu.dungeon.terminal_panes",
            "Correct all the panes!? *", "Correct all the panes!", "Correct all the panes ");
    static final List<TextPattern> ALL = List.of(TITLE);

    private PanesPatterns() {}
}
