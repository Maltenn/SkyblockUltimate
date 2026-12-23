package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * What each stack means, read once per instance: the game hands out the same {@link SkyblockItem} until the stack
 * changes. Clear it when anything besides the stack changes the answer. Client thread only.
 */
final class StackMemo<T> {
    /** More than an open menu and the inventory show together. */
    static final int LIMIT = 128;

    private final Map<SkyblockItem, T> known = new IdentityHashMap<>();
    private final Function<SkyblockItem, T> reader;

    /** @param reader never answers null */
    StackMemo(Function<SkyblockItem, T> reader) {
        this.reader = reader;
    }

    T get(SkyblockItem item) {
        T value = known.get(item);
        if (value == null) {
            value = reader.apply(item);
            if (known.size() >= LIMIT) known.clear();
            known.put(item, value);
        }
        return value;
    }

    void clear() {
        known.clear();
    }

    int size() {
        return known.size();
    }
}
