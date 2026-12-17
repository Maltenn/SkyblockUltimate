package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PanesPatterns {
    /** Source: Skyblocker LightsOnTerminal.java; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.dungeon.terminal_panes",
            "Correct all the panes!? *", "Correct all the panes!", "Correct all the panes ");
    static final List<TextPattern> ALL = List.of(TITLE);

    private PanesPatterns() {}
}
