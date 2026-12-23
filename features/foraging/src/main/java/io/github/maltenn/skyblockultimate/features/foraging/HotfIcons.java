package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * What each icon of the forest tree is. The menu reader and the slot marks ask for the same icons with every repaint, so
 * a perk is read again only when its lore changed or a pattern was corrected. Client thread only.
 */
final class HotfIcons {
    enum Kind { HEART, PERK, OTHER }

    /** @param perk only for {@link Kind#PERK} */
    record Icon(Kind kind, HotfPerk perk) {}

    private record Known(List<String> lore, Icon icon) {}

    private static final Icon HEART = new Icon(Kind.HEART, null);
    private static final Icon OTHER = new Icon(Kind.OTHER, null);
    /** More than the tree has icons. */
    private static final int LIMIT = 256;
    private static final List<TextPattern> PATTERNS = Stream.concat(HotfPerk.LINES.stream(),
            Stream.of(ForagingPatterns.HEART, ForagingPatterns.FILLER, ForagingPatterns.RESET)).toList();

    private final Pattern[] basis = new Pattern[PATTERNS.size()];
    private final Map<String, Known> known = new HashMap<>();

    Icon get(String name, List<String> lore) {
        for (int i = 0; i < basis.length; i++) {
            Pattern now = PATTERNS.get(i).compiled();
            if (basis[i] != now) {
                basis[i] = now;
                known.clear();
            }
        }
        var last = known.get(name);
        // Only a perk depends on its lore.
        if (last != null && (last.icon.perk == null || last.lore.equals(lore))) return last.icon;
        var icon = read(name, lore);
        if (known.size() >= LIMIT) known.clear();
        known.put(name, new Known(lore, icon));
        return icon;
    }

    private static Icon read(String name, List<String> lore) {
        if (ForagingPatterns.HEART.compiled().matcher(name).matches()) return HEART;
        if (name.isBlank() || ForagingPatterns.FILLER.compiled().matcher(name).matches()
                || ForagingPatterns.RESET.compiled().matcher(name).matches()) return OTHER;
        return new Icon(Kind.PERK, HotfPerk.read(name, lore));
    }
}
