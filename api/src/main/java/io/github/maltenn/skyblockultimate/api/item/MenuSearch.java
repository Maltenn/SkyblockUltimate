package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Supplier;

/**
 * The words in the search box over menus, and the same reading of such words for items a feature
 * remembers: every word must appear in the name, lore or id, {@code aotv} finds the Aspect of the
 * Void, {@code sharpness 7} finds Sharpness VII, {@code -word} excludes and {@code >1m} compares the
 * worth of the stack. Open menu panels are asked again when the box changes. Client thread only.
 */
@Experimental
public interface MenuSearch {
    /** What the box holds, empty while it is empty or switched off. */
    String query();

    /** Puts words in the box, kept for the menu that opens next. */
    void show(String words);

    Filter filter(String words);

    /** An item made ready to be searched many times. Colour codes are ignored. */
    Text text(String name, String id, List<String> lore);

    /** Only for {@link Filter}. */
    @Experimental
    interface Text {}

    @Experimental
    interface Filter {
        /** No words: everything matches. */
        boolean isEmpty();

        /** @param worth the whole stack's, asked only when the words compare it */
        boolean matches(Text text, Supplier<OptionalDouble> worth);

        /** Whether all words are in the name or id, so the item is meant and not only mentioned in lore. */
        boolean names(Text text);
    }
}
