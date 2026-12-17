package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import java.util.Locale;
import java.util.Set;

final class NameList {
    private NameList() {}

    static Set<String> parse(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        Set<String> names = ItemLocks.parse(lower);
        for (String entry : lower.split(",")) {
            if (!entry.isBlank()) {
                names.add(entry.strip());
            }
        }
        return names;
    }
}
