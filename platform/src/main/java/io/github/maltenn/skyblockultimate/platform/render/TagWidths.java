package io.github.maltenn.skyblockultimate.platform.render;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.function.BiPredicate;

/**
 * The game builds every name tag anew for each frame and measures it again. This hands back the equal tag
 * of an earlier frame and remembers its width. Only tags seen twice are measured into the table, so
 * a tag that changes every frame costs one comparison and never fills it.
 */
final class TagWidths<T> {
    private static final int CAP = 2048;

    private final Int2ObjectOpenHashMap<T> tags = new Int2ObjectOpenHashMap<>();
    private final Reference2IntOpenHashMap<T> widths = new Reference2IntOpenHashMap<>();

    private final BiPredicate<T, T> same;

    TagWidths(BiPredicate<T, T> same) {
        this.same = same;
        widths.defaultReturnValue(-1);
    }

    T same(int id, T drawn) {
        T before = tags.get(id);
        if (before != null && same.test(before, drawn)) {
            widths.putIfAbsent(before, -1);
            return before;
        }
        if (tags.size() >= CAP) clear();
        if (before != null) widths.removeInt(before);
        tags.put(id, drawn);
        return drawn;
    }

    /** This very tag will be drawn again. */
    void repeats(T tag) {
        if (widths.size() >= CAP) clear();
        widths.putIfAbsent(tag, -1);
    }

    int width(T tag) {
        return widths.getInt(tag);
    }

    void measured(T tag, int width) {
        if (widths.containsKey(tag)) widths.put(tag, width);
    }

    void clear() {
        tags.clear();
        widths.clear();
    }
}
