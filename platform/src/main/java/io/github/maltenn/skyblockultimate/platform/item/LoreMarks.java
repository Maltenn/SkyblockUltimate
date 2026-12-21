package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry.OwnedEdit;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Function;

/** One tooltip, visited in display order. Index only the current edit's server text. */
final class LoreMarks {
    static final String SUFFIX = "\u2009*";
    static final int COLOR = 0x777777;

    private final boolean recoloured;
    private final boolean added;
    private final Set<Id> edits = new LinkedHashSet<>();
    private final Set<Id> additions = new LinkedHashSet<>();
    private OwnedEdit current;
    private Set<String> originals;

    LoreMarks(boolean recoloured, boolean added) {
        this.recoloured = recoloured;
        this.added = added;
    }

    boolean rewrite(OwnedEdit owner, LoreLine line, List<String> lore) {
        if (line.original() >= 0) return false;
        String text = line.plain();
        if (text.isBlank()) return false;
        if (!recoloured) {
            if (current != owner) {
                originals = new HashSet<>(lore.subList(owner.edit().from(), owner.edit().to()));
                current = owner;
            }
            if (originals.contains(text)) return false;
        }
        edits.add(owner.owner());
        return true;
    }

    boolean append(Id owner, String text, boolean styled) {
        if (text.isBlank()) return false;
        if (added) additions.add(owner);
        return !styled;
    }

    String note(boolean shift, boolean enabled, boolean breakdown, Function<Id, String> name) {
        if (!shift || !enabled || breakdown) return "";
        var parts = new StringJoiner(" · ");
        int total = edits.size();
        for (var owner : additions) if (!edits.contains(owner)) total++;
        int shown = names(parts, "Edited by ", edits, Set.of(), 3, name);
        shown += names(parts, "Added by ", additions, edits, 3 - shown, name);
        return total > shown ? parts + " +" + (total - shown) : parts.toString();
    }

    private static int names(StringJoiner parts, String prefix, Set<Id> owners, Set<Id> exclude,
                             int limit, Function<Id, String> name) {
        var labels = new StringJoiner(", ");
        int count = 0;
        for (var owner : owners) {
            if (count == limit) break;
            if (exclude.contains(owner)) continue;
            String label = name.apply(owner);
            labels.add(label == null || label.isBlank() ? owner.value() : label);
            count++;
        }
        if (count > 0) parts.add(prefix + labels);
        return count;
    }
}
