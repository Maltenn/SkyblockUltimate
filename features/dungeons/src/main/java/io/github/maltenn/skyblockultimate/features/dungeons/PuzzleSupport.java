package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.regex.Pattern;

/** What the puzzle and device solvers share. */
final class PuzzleSupport {
    private PuzzleSupport() {
    }

    /** The pattern as the data repository corrects it, else the built-in one. */
    static Pattern compiled(SkyblockState game, TextPattern pattern) {
        try {
            return game.compiled(pattern);
        } catch (IllegalArgumentException missing) {
            return pattern.compiled();
        }
    }

    /** {@code RRGGBB} or {@code AARRGGBB} as a colour, {@code fallback} for anything else. */
}
