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
    static int color(String text, int fallback) {
        if (text.length() != 6 && text.length() != 8) {
            return fallback;
        }
        int value = text.length() == 6 ? 255 : 0;
        for (int i = 0; i < text.length(); i++) {
            int digit = Character.digit(text.charAt(i), 16);
            if (digit < 0) {
                return fallback;
            }
            value = value * 16 + digit;
        }
        return value;
    }
}
