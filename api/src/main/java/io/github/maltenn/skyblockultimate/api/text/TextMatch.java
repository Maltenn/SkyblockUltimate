package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.regex.MatchResult;

/**
 * A text that matched a {@link TextPattern}.
 *
 * @param pattern the pattern as registered (not a remote override of it)
 * @param text the full plain text
 */
@Experimental
public record TextMatch(TextPattern pattern, String text, MatchResult result) {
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
