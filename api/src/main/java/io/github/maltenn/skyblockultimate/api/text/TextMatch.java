package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.regex.MatchResult;

/**
 * A text that matched a {@link TextPattern}.
 *
 * @param pattern the pattern as registered (not a remote override of it)
 * @param text the full plain text
 * @param formatted the same text with section-sign colour codes, or the plain text where they were not read
 */
@Experimental
public record TextMatch(TextPattern pattern, String text, MatchResult result, String formatted) {
    public TextMatch(TextPattern pattern, String text, MatchResult result) {
        this(pattern, text, result, text);
    }

    /**
     * The colour code ({@code '6'} for gold) in force where the named group starts; {@code 0} without
     * one, or when the group took no part.
     */
    public char colour(String name) {
        int left = result.start(name);
        if (left < 0) {
            return 0;
        }
        char colour = 0;
        for (int i = 0; i < formatted.length(); i++) {
            char c = formatted.charAt(i);
            if (c == '\u00a7' && i + 1 < formatted.length()) {
                char code = Character.toLowerCase(formatted.charAt(++i));
                if (code == 'r') {
                    colour = 0;
                } else if ("0123456789abcdef".indexOf(code) >= 0) {
                    colour = code;
                }
            } else if (left-- == 0) {
                return colour;
            }
        }
        return 0;
    }

    /** The named group, or {@code null} if that part of the expression did not take part. */
    public String group(String name) {
        return result.group(name);
    }

    /**
     * The named group as a whole number. Thousands separators are ignored.
     *
     * @throws NumberFormatException if the group is absent or not a number
     */
    public long number(String name) {
        String value = group(name);
        if (value == null) {
            throw new NumberFormatException("group '" + name + "' is absent");
        }
        return Long.parseLong(value.replace(",", ""));
    }
}
