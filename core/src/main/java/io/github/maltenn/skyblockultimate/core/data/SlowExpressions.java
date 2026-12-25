package io.github.maltenn.skyblockultimate.core.data;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Finds expressions that take longer than the game would run on a line that almost fits. Java itself takes the
 * sting out of {@code (a+)+b}, but not when a back reference follows or many {@code .*} stand in a row. Patterns run on
 * the client thread and a match cannot be stopped, so one bad override would freeze every player's game. This tries
 * each on its own examples, stretched and spoiled, and counts the characters it reads. It cannot prove an
 * expression quick; it catches the usual mistakes.
 */
final class SlowExpressions {
    /** Characters one try may read. Every sensible expression stays far below on a line of this length. */
    private static final int MOST_READ = 5_000_000;
    /** After this many in all tries of one expression it has been tried enough. */
    private static final int ENOUGH_READ = 50_000_000;
    /**
     * Repeats of one character. Far more than the game sends, and enough to tell an expression that never ends from one
     * that is only clumsy: with 200, six of the mod's own patterns were refused, so no fix for them could be sent.
     */
    private static final int STRETCH = 60;
    /** Where an example is stretched: its first characters, which is where the groups are. */
    private static final int PLACES = 60;

    private SlowExpressions() {
    }

    static boolean slow(Pattern expression, List<String> examples) {
        int read = 0;
        try {
            for (String example : examples) {
                read += tryOn(expression, example) + tryOn(expression, example + "\u0001");
                for (int i = 0; i < Math.min(example.length(), PLACES); i++) {
                    if (i > 0 && example.charAt(i) == example.charAt(i - 1)) {
                        continue;
                    }
                    String start = example.substring(0, i) + example.substring(i, i + 1).repeat(STRETCH);
                    read += tryOn(expression, start + "\u0001")
                            + tryOn(expression, start + example.substring(i) + "\u0001");
                    if (read > ENOUGH_READ) {
                        return false;
                    }
                }
            }
            return false;
        } catch (TooMuch | StackOverflowError e) {
            return true;
        }
    }

    /** @return how many characters it read */
    private static int tryOn(Pattern expression, String text) {
        int[] read = new int[1];
        expression.matcher(new Counted(text, read)).matches();
        return read[0];
    }

    private static final class TooMuch extends RuntimeException {
        private static final long serialVersionUID = 1L;

        TooMuch() {
            super(null, null, false, false);
        }
    }

    private record Counted(CharSequence text, int[] read) implements CharSequence {
        @Override
        public char charAt(int index) {
            if (++read[0] > MOST_READ) {
                throw new TooMuch();
            }
            return text.charAt(index);
        }

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return new Counted(text.subSequence(start, end), read);
        }

        @Override
        public String toString() {
            return text.toString();
        }
    }
}
