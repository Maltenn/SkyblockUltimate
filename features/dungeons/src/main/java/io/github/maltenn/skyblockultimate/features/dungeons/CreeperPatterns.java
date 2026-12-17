package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class CreeperPatterns {
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.creeper_puzzle",
            "(?i)^creeper beams?$", "Creeper Beams", "creeper beams", "Creeper Beam");
    public static final List<TextPattern> ALL = List.of(PUZZLE);

    private CreeperPatterns() {}
}
