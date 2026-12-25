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

    /** Project accepted edits without display-only suffixes. Never count a removed description. */
    static List<String> visible(List<String> lore, List<OwnedEdit> edits) {
        if (edits.isEmpty()) return lore;
        var projected = new java.util.ArrayList<>(lore);
        for (var owned : edits.reversed()) {
            var edit = owned.edit();
            projected.subList(edit.from(), edit.to()).clear();
            projected.addAll(edit.from(), edit.lines().stream()
                    .map(line -> line.original() < 0 ? line.plain() : lore.get(line.original())).toList());
        }
        return List.copyOf(projected);
    }

    /**
     * Removes the hidden lines above the lore. The whole lore must follow the title unbroken. Compare by value:
     * ItemLore.styledLines() is a lazy view that builds new components on every read, so identity never matches.
     */
    static <T> void removeVanilla(List<T> lines, List<T> styled, List<T> hide) {
        if (hide.isEmpty() || styled.isEmpty()) return;
        var lore = List.copyOf(styled);
        for (int start = 1; start <= lines.size() - lore.size(); start++) {
            if (!lines.subList(start, start + lore.size()).equals(lore)) continue;
            for (int i = start - 1; i > 0; i--) {
                if (hide.contains(lines.get(i))) lines.remove(i);
            }
            return;
        }
    }

    /** Work backwards so earlier indices still refer to the original tooltip. */
    static <T> void insertMenuLines(List<T> lines, List<String> lore, List<MenuLine> extra,
                                    Function<T, String> plain, Function<TooltipLine, T> build) {
        menuLines(lines, lore, extra, new java.util.BitSet(), plain, build);
    }

    /** The same, and takes out the hidden lore lines. */
    static <T> void menuLines(List<T> lines, List<String> lore, List<MenuLine> extra, java.util.BitSet hidden,
                              Function<T, String> plain, Function<TooltipLine, T> build) {
        if (lines.isEmpty() || extra.isEmpty() && hidden.isEmpty()) return;
        // Menu lore is cleaned: no icon glyphs, plain spaces, no trailing blanks.
        int start = locate(lines, lore, line -> CleanText.clean(plain.apply(line)));
        int left = start >= 0 ? hidden.length() - 1 : -1;
        for (int i = extra.size() - 1; i >= 0; i--) {
            var entry = extra.get(i);
            for (; left > entry.after(); left = hidden.previousSetBit(left - 1)) lines.remove(start + left);
            if (entry.after() == -1) lines.add(1, build.apply(entry.line()));
            else if (start >= 0) lines.add(start + entry.after() + 1, build.apply(entry.line()));
        }
        for (; left >= 0; left = hidden.previousSetBit(left - 1)) lines.remove(start + left);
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
