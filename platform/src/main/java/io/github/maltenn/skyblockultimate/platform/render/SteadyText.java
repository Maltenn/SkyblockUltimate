package io.github.maltenn.skyblockultimate.platform.render;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Lines of text in the world that are the very same line as in the frame before. The game looks up and places
 * every letter of every name tag and sign again for each frame; for such a line the letters are kept. A line that
 * is new each frame costs one entry in a set and is never kept.
 *
 * @param <L> a line, told apart by identity
 * @param <T> its placed letters
 */
final class SteadyText<L, T> {
    private static final int CAP = 2048;
    /** A line that is fading or changing colour looks new each frame; its old looks never come back. */
    static final int LOOKS = 8;

    /** How a line is drawn; the same line is often drawn twice, once to be seen through walls. */
    record Look(float x, float y, int color, boolean shadow, int background) {
    }

    private record Kept<T>(Object font, Look look, T letters, Kept<T> next) {
    }

    private final Reference2ObjectOpenHashMap<L, Kept<T>> kept = new Reference2ObjectOpenHashMap<>();
    private final Predicate<L> steady;
    private ReferenceOpenHashSet<L> before = new ReferenceOpenHashSet<>();
    private ReferenceOpenHashSet<L> now = new ReferenceOpenHashSet<>();
    private Object glyphs;

    /** {@code steady} says no for lines whose letters change by themselves. */
    SteadyText(Predicate<L> steady) {
        this.steady = steady;
    }

    void frame() {
        var last = before;
        before = now;
        now = last;
        now.clear();
    }

    /** {@code glyphs} is another object after the fonts were loaded again; the letters kept until then are gone. */
    T letters(L line, Object font, Object glyphs, Look look, Supplier<T> place) {
        if (this.glyphs != glyphs) {
            clear();
            this.glyphs = glyphs;
        }
        Kept<T> first = kept.get(line);
        int looks = 0;
        for (Kept<T> one = first; one != null; one = one.next) {
            if (one.font == font && one.look.equals(look)) return one.letters;
            looks++;
        }
        T letters = place.get();
        if (first == null && !before.contains(line)) {
            if (now.size() < CAP) now.add(line);
        } else if (first != null || steady.test(line)) {
            if (kept.size() >= CAP) kept.clear();
            kept.put(line, new Kept<>(font, look, letters, looks < LOOKS ? first : null));
        }
        return letters;
    }

    /** How many placed lines are held, over all looks. */
    int size() {
        int size = 0;
        for (Kept<T> one : kept.values()) {
            for (; one != null; one = one.next) size++;
        }
        return size;
    }

    void clear() {
        kept.clear();
        before.clear();
        now.clear();
        glyphs = null;
    }
}
