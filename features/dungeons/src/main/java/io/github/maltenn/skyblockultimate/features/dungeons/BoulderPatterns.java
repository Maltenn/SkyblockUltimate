package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Awaiting a dungeon tab recording. */
public final class BoulderPatterns {
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.boulder_puzzle",
            "(?i)^boulder$", "Boulder", "boulder");
    public static final List<TextPattern> ALL = List.of(PUZZLE);

    private BoulderPatterns() {}
}
