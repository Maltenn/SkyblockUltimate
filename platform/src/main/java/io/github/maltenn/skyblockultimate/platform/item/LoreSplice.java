package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.LoreEdit;
import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import java.util.List;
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
