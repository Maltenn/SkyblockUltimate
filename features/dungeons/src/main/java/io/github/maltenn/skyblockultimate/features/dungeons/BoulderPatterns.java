package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class BoulderPatterns {
    /** Puzzle name in the tab Puzzles widget. Source: Odin DungeonEnums.kt (Puzzle), DungeonListener.kt; OBSERVED */
    public static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.boulder_puzzle",
            "(?i)^boulder$", "Boulder", "boulder");
    public static final List<TextPattern> ALL = List.of(PUZZLE);

    private BoulderPatterns() {}
}
