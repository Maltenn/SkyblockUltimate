package io.github.maltenn.skyblockultimate.core.custom;

import java.util.regex.Pattern;

/**
 * Whether a pattern somebody else wrote is safe to run. {@link SlowPattern} counts how often a pattern looks at
 * the line, but some can keep the game busy without looking: {@code (?:){2000000000}} or many {@code (|)} in a
 * row. So a part that may match nothing cannot be repeated or optional here, and only one choice of an
 * alternation may match nothing. Rare notations that are hard to judge are refused too.
 */
final class ForeignPattern {
    private static final Pattern REPEAT = Pattern.compile("[?*+]|\\{([0-9]{1,9})(?:,[0-9]{0,9})?\\}");
    private static final Pattern GROUP = Pattern.compile("\\(\\?(?:[imsu-]*[:)]|[=!>]|<[=!]|<[A-Za-z][A-Za-z0-9]*>)");

    private final String text;
    private int at;

    private ForeignPattern(String text) {
        this.text = text;
    }

    /** The pattern is one that {@link Pattern} takes. */
    static boolean isSafe(Pattern pattern) {
        var scan = new ForeignPattern(pattern.pattern());
        try {
            scan.choices();
            return scan.at == scan.text.length() && !SlowPattern.is(pattern);
        } catch (Refused | IndexOutOfBoundsException no) {
            return false;
        }
    }

    private static final class Refused extends RuntimeException {
        private static final long serialVersionUID = 1;

        Refused() {
            super(null, null, false, false);
        }
    }

    private boolean next(char c) {
        return at < text.length() && text.charAt(at) == c;
    }

    /** All that is separated by "|". Whether each choice takes at least one character. */
    private boolean choices() {
        int empty = sequence() ? 0 : 1;
        while (next('|')) {
            at++;
            if (!sequence()) empty++;
        }
        if (empty > 1) throw new Refused();
        return empty == 0;
    }

    private boolean sequence() {
        boolean takes = false;
        while (at < text.length() && !next('|') && !next(')')) {
            boolean one = part();
            var repeat = REPEAT.matcher(text).region(at, text.length());
            if (repeat.lookingAt()) {
                if (!one) throw new Refused();
                String how = repeat.group();
                at = repeat.end();
                if (next('?') || next('+')) at++;
                if (next('{')) throw new Refused();
                one = how.equals("+") || repeat.group(1) != null && Integer.parseInt(repeat.group(1)) > 0;
            }
            takes |= one;
        }
        return takes;
    }

    /** One part without its repetition. Whether it takes at least one character. */
    private boolean part() {
        char c = text.charAt(at);
        switch (c) {
            case '(' -> {
                String head = "(";
                if (text.startsWith("(?", at)) {
                    var kind = GROUP.matcher(text).region(at, text.length());
                    if (!kind.lookingAt()) throw new Refused();
                    head = kind.group();
                }
                at += head.length();
                if (head.length() > 1 && head.endsWith(")")) return false;
                boolean takes = choices();
                if (!next(')')) throw new Refused();
                at++;
                return takes && !head.matches("\\(\\?<?[=!]");
            }
            case '[' -> {
                at++;
                if (next('^')) at++;
                if (next(']')) throw new Refused();
                for (; !next(']'); at++) {
                    if (next('[') || text.startsWith("&&", at)) throw new Refused();
                    if (next('\\')) escape();
                    if (at >= text.length()) throw new Refused();
                }
                at++;
                return true;
            }
            case '\\' -> {
                boolean takes = escape();
                at++;
                return takes;
            }
            case '{' -> throw new Refused();
            default -> {
                at++;
                return c != '^' && c != '$';
            }
        }
    }

    /** From a backslash to the last character that belongs to it. */
    private boolean escape() {
        char c = text.charAt(++at);
        if ("QEcXkG".indexOf(c) >= 0) throw new Refused();
        if ("pPxN".indexOf(c) >= 0 && text.startsWith("{", at + 1)) {
            at = text.indexOf('}', at);
            if (at < 0) throw new Refused();
            return true;
        }
        if (c == 'b' && text.startsWith("{", at + 1)) throw new Refused();
        return "bBAZz".indexOf(c) < 0 && !(c >= '1' && c <= '9');
    }
}
