package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class StoragePatterns {
    private StoragePatterns() {}

    static final TextPattern OVERVIEW = TextPattern.anchored("menu.storage.overview", "Storage",
            "Storage", "Storage");
    static final TextPattern ENDER = TextPattern.anchored("menu.storage.ender_page", "Ender Chest",
            "Ender Chest(?: \\((?<page>[1-9][0-9]?)/(?<pages>[1-9][0-9]?)\\))?",
            "Ender Chest (1/9)", "Ender Chest (4/5)", "Ender Chest");
    static final TextPattern BACKPACK = TextPattern.anchored("menu.storage.backpack_page", "Backpack",
            "\\S.* Backpack \\(Slot #(?<slot>[1-9][0-9]?)\\)",
            "Jumbo Backpack (Slot #4)", "Small Backpack (Slot #12)");
    static final List<TextPattern> ALL = List.of(OVERVIEW, ENDER, BACKPACK);
}
