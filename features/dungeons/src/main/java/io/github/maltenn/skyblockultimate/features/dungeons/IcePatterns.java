package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class IcePatterns {
    /** Puzzle name in the tab Puzzles widget. Source: Odin DungeonEnums.kt (Puzzle), DungeonListener.kt; OBSERVED */
    public static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.ice_fill_puzzle",
            "(?i)^ice\\s+fill$", "Ice Fill", "Ice fill");
    public static final List<TextPattern> ALL = List.of(PUZZLE);

    private IcePatterns() {}
}
