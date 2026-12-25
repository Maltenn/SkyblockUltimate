package io.github.maltenn.skyblockultimate.domain.text;

/**
 * Normalises sidebar and tab-list text before matching.
 *
 * <p>Hypixel builds each sidebar line from a team prefix, a filler name and a team suffix. The
 * filler is often an emoji or an invisible character that only keeps lines unique, and some lines
 * still carry legacy colour codes inside their literal text. Both are noise for a parser, so this
 * removes legacy codes, characters outside the Basic Multilingual Plane (the emoji fillers; every
 * symbol Hypixel uses as meaning, such as {@code ⏣ ф ♲ ☀}, is inside it), zero-width and other
 * invisible format characters, and turns non-breaking spaces into plain spaces.
 */
public final class CleanText {
    private CleanText() {
    }

    /** The cleaned text, with trailing whitespace removed and leading whitespace kept. */
    public static String clean(String text) {
        int length = text.length();
        int first = 0;
        while (first < length && isKept(text.charAt(first))) {
            first++;
        }
        if (first == length) {
            return text.stripTrailing(); // nearly every line: no copy
        }
        StringBuilder out = new StringBuilder(length);
        out.append(text, 0, first);
        for (int i = first; i < length; ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            if (codePoint == '§') {
                if (i < length) {
                    i += Character.charCount(text.codePointAt(i));
                }
                continue;
            }
            if (Character.isSupplementaryCodePoint(codePoint)) {
                continue;
            }
            int type = Character.getType(codePoint);
            if (type == Character.FORMAT || type == Character.CONTROL || type == Character.PRIVATE_USE) {
                continue;
            }
            if (codePoint == ' ' || codePoint == ' ' || codePoint == ' ') {
                out.append(' ');
                continue;
            }
            out.appendCodePoint(codePoint);
        }
        return out.toString().stripTrailing();
    }

    /** Whether {@link #clean} surely leaves this character as it is. Surrogates are for the full look. */
    private static boolean isKept(char c) {
        if (c < 0x7f) {
            return c >= ' ';
        }
        if (c == '§' || c == '\u00a0' || c == '\u2007' || c == '\u202f') {
            return false;
        }
        int type = Character.getType(c);
        return type != Character.FORMAT && type != Character.CONTROL && type != Character.PRIVATE_USE
                && type != Character.SURROGATE;
    }

    /** A validated decimal capture with optional grouping and compact magnitude. */
    public static double amount(String raw) {
        String digits = raw.replace(",", "");
        if (digits.isEmpty()) throw new NumberFormatException("Empty amount");
        double factor = switch (Character.toLowerCase(digits.charAt(digits.length() - 1))) {
            case 'k' -> 1e3;
            case 'm' -> 1e6;
            case 'b' -> 1e9;
            default -> 1;
        };
        if (factor != 1) digits = digits.substring(0, digits.length() - 1);
        return Double.parseDouble(digits) * factor;
    }

    /** A whole number written with thousands separators, or null if it is not one. */
    public static Long number(String digits) {
        if (digits == null) {
            return null;
        }
        String plain = digits.replace(",", "").strip();
        if (plain.isEmpty() || plain.length() > 18) {
            return null;
        }
        for (int i = 0; i < plain.length(); i++) {
            if (!Character.isDigit(plain.charAt(i))) {
                return null;
            }
        }
        return Long.parseLong(plain);
    }
}
