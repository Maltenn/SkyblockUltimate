package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified until an F7 capture. */
public final class IcePatterns {
    public static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.ice_fill_puzzle",
            "(?i)^ice\\s+fill$", "Ice Fill", "Ice fill");
    public static final List<TextPattern> ALL = List.of(PUZZLE);

    private IcePatterns() {}
}
