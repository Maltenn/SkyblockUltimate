package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class WaterPatterns {
    /** Source: Odin DungeonEnums.kt (Puzzle WATER_BOARD), Skyblocker water-puzzle.json name,
     * SkyHanni/Skyblocker tab puzzle widget; OBSERVED */
    public static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.water_board_puzzle",
            "(?i)^water\\s+board$", "Water Board", "Water board");
    public static final List<TextPattern> ALL = List.of(PUZZLE);

    private WaterPatterns() {}
}
