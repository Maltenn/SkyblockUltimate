package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class SilverfishPatterns {
    /** Puzzle name in the tab Puzzles widget. Source: Odin DungeonEnums.kt (Puzzle), DungeonListener.kt; OBSERVED */
    public static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.silverfish_puzzle",
            "(?i)^ice path$", "Ice Path", "ice path");
    public static final List<TextPattern> ALL = List.of(PUZZLE);

    private SilverfishPatterns() {}
}
