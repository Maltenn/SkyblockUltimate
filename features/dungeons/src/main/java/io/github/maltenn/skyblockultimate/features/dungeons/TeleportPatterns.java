package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class TeleportPatterns {
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.teleport_puzzle",
            "(?i)^teleport maze\\s*$", "Teleport Maze", "teleport maze", "Teleport Maze ");
    public static final List<TextPattern> ALL = List.of(PUZZLE);

    private TeleportPatterns() {}
}
