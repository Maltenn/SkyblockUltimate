package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/** Replace the half-open range [from, to) in the item's original lore. */
@Experimental
public record LoreEdit(int from, int to, List<LoreLine> lines) {
    public LoreEdit {
        if (from < 0 || to < from) {
            throw new IllegalArgumentException("Invalid lore range");
        }
        lines = List.copyOf(lines);
    }
}
