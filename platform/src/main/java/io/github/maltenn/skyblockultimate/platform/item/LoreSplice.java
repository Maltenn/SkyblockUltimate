package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.LoreEdit;
import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry.OwnedEdit;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntFunction;

@Experimental
final class LoreSplice {
    private LoreSplice() { }

    static int locate(List<String> tooltip, List<String> lore) {
        return locate(tooltip, lore, Function.identity());
    }

    static <T> int locate(List<T> tooltip, List<String> lore, Function<T, String> plain) {
        if (lore.isEmpty()) return -1;
        for (int start = 1; start <= tooltip.size() - lore.size(); start++) {
            int i = 0;
            while (i < lore.size() && lore.get(i).equals(plain.apply(tooltip.get(start + i)))) i++;
            if (i == lore.size()) return start;
        }
        return -1;
    }

    /** Work backwards so earlier indices still refer to the original tooltip. */
    static <T> void insertMenuLines(List<T> lines, List<String> lore, List<MenuLine> extra,
                                    Function<T, String> plain, Function<TooltipLine, T> build) {
        if (lines.isEmpty() || extra.isEmpty()) return;
        // Menu lore is cleaned: no icon glyphs, plain spaces, no trailing blanks.
        int start = locate(lines, lore, line -> CleanText.clean(plain.apply(line)));
        for (int i = extra.size() - 1; i >= 0; i--) {
            var entry = extra.get(i);
            if (entry.after() == -1) lines.add(1, build.apply(entry.line()));
            else if (start >= 0) lines.add(start + entry.after() + 1, build.apply(entry.line()));
        }
    }

    /** Sorted edits in display order, so the note can keep first appearance order. */
    static <T> boolean apply(List<T> tooltip, int start, List<OwnedEdit> edits,
                             IntFunction<T> original, BiFunction<OwnedEdit, LoreLine, T> build) {
        if (start < 1 || edits.isEmpty()) return false;
        int offset = start;
        for (var owned : edits) {
            var edit = owned.edit();
            var lines = edit.lines().stream().map(line -> line.original() < 0
                    ? build.apply(owned, line) : original.apply(line.original())).toList();
            tooltip.subList(offset + edit.from(), offset + edit.to()).clear();
            tooltip.addAll(offset + edit.from(), lines);
            offset += lines.size() - (edit.to() - edit.from());
        }
        return true;
    }

    static <T> boolean apply(List<T> tooltip, int start, List<LoreEdit> edits,
                             IntFunction<T> original, Function<LoreLine, T> build) {
        if (start < 1 || edits.isEmpty()) return false;
        for (LoreEdit edit : edits.reversed()) {
            var lines = edit.lines().stream().map(line -> line.original() < 0
                    ? build.apply(line) : original.apply(line.original())).toList();
            tooltip.subList(start + edit.from(), start + edit.to()).clear();
            tooltip.addAll(start + edit.from(), lines);
        }
        return true;
    }
}
