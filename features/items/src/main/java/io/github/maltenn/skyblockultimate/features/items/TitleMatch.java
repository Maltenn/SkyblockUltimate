package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.regex.Pattern;

/**
 * Whether a menu title fits a pattern. An open menu reports the same title with every update and for every slot, so
 * the last answer is kept until the title or the expression in force changes.
 */
final class TitleMatch {
    // One immutable record, so a reader never sees half an answer.
    private record Answer(String title, Pattern compiled, boolean fits) {}

    private final TextPattern pattern;
    private Answer last;

    TitleMatch(TextPattern pattern) {
        this.pattern = pattern;
    }

    boolean test(String title) {
        Pattern compiled = pattern.compiled();
        Answer known = last;
        if (known == null || known.compiled != compiled || !known.title.equals(title)) {
            known = new Answer(title, compiled, compiled.matcher(title).matches());
            last = known;
        }
        return known.fits;
    }

    /** As {@code SlotLabels.match}: the literal the pattern is anchored on must be there, outer spaces do not count. */
    boolean anchored(String title) {
        return (pattern.anchor().isEmpty() || title.contains(pattern.anchor().get())) && test(title.strip());
    }
}
