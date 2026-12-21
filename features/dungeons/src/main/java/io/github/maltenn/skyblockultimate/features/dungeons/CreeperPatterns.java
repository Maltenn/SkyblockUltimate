package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class CreeperPatterns {
    /** Puzzle name in the tab Puzzles widget. Source: Odin DungeonEnums.kt (Puzzle), DungeonListener.kt; OBSERVED */
    public static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.creeper_puzzle",
            "(?i)^creeper beams?$", "Creeper Beams", "creeper beams", "Creeper Beam");
    public static final List<TextPattern> ALL = List.of(PUZZLE);

    private CreeperPatterns() {}
}
