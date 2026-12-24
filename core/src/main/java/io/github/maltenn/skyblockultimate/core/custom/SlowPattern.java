package io.github.maltenn.skyblockultimate.core.custom;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Whether a pattern can take so long on an ordinary chat line that the game would stand still, such as
 * {@code (.*)(.*)(.*)(.*)x}. It is tried on a few lines and given up after a number of steps; a rule's
 * pattern gets the same number of steps for every real line, because no sample proves it for all of them.
 */
public final class SlowPattern {
    /** A line this short is done in far fewer by any pattern that is fine; this many take about ten milliseconds. */
    private static final int MOST_STEPS = 2_000_000;
    private static final List<String> LINES = List.of(
            "[MVP+] Alex: selling 64x Enchanted Diamond Block for 1,250,000 coins at the hub, visit me or whisper before the auction "
                    + "ends in 12m 40s! RARE DROP! Party > You found 3 secrets (+15% Magic Find)",
            "a".repeat(24) + "!", "word ".repeat(5) + "!", "1".repeat(12) + "!");

    private SlowPattern() {
    }

    public static boolean is(Pattern pattern) {
        try {
            for (String line : LINES) pattern.matcher(limited(line)).find();
            return false;
        } catch (TooSlow | StackOverflowError slow) {
            return true;
        }
    }

    /** Whether the pattern is in the line. One that takes too long to tell is not. */
    public static boolean finds(Pattern pattern, String line) {
        try {
            return pattern.matcher(limited(line)).find();
        } catch (TooSlow | StackOverflowError slow) {
            return false;
        }
    }

    /** The line for a matcher that throws {@link TooSlow} when it takes too many steps. */
    static CharSequence limited(String line) {
        return new Counted(line, new int[] {MOST_STEPS});
    }

    static final class TooSlow extends RuntimeException {
        private static final long serialVersionUID = 1;

        TooSlow() {
            super(null, null, false, false);
        }
    }

    /** A line that counts how often it is looked at. */
    private record Counted(String line, int[] left) implements CharSequence {
        @Override
        public int length() {
            return line.length();
        }

        @Override
        public char charAt(int index) {
            if (--left[0] < 0) throw new TooSlow();
            return line.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return new Counted(line.substring(start, end), left);
        }

        @Override
        public String toString() {
            return line;
        }
    }
}
