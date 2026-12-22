package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

@io.github.maltenn.skyblockultimate.api.annotation.Experimental
public final class StoragePatterns {
    private StoragePatterns() {}

    /** Source: Skyblocker BackpackPreview.java; OBSERVED */
    public static final TextPattern OVERVIEW = TextPattern.anchored("menu.storage.overview", "Storage",
            "Storage", "Storage");
    /** Source: SkyHanni StorageApi.kt; OBSERVED */
    public static final TextPattern ENDER = TextPattern.anchored("menu.storage.ender_page", "Ender Chest",
            "Ender Chest(?: \\((?<page>[1-9][0-9]?)/(?<pages>[1-9][0-9]?)\\))?",
            "Ender Chest (2/9)", "Ender Chest (1/9)", "Ender Chest (4/5)", "Ender Chest");
    /** Source: SkyHanni StorageApi.kt; OBSERVED */
    public static final TextPattern BACKPACK = TextPattern.anchored("menu.storage.backpack_page", "Backpack",
            "\\S.* Backpack \\(Slot #(?<slot>[1-9][0-9]?)\\)",
            "Jumbo Backpack (Slot #2)", "Jumbo Backpack (Slot #6)", "Jumbo Backpack (Slot #4)", "Small Backpack (Slot #12)", "Greater Backpack (Slot #18)");
    /** Source: SkyHanni StorageApi.kt storage.rift; OBSERVED */
    public static final TextPattern RIFT = TextPattern.anchored("menu.storage.rift_page", "Rift Storage",
            "Rift Storage(?: \\((?<page>[12])/2\\))?", "Rift Storage", "Rift Storage (1/2)", "Rift Storage (2/2)");
    /** Source: Skysoft StorageOverlayController.kt enderChestTitlePattern, no example strings; UNVERIFIED (ours) */
    public static final TextPattern STAR_ENDER = TextPattern.anchored("menu.storage.ender_star", "Ender Chest",
            "Ender Chest ✦ \\((?<page>[1-9])/(?<pages>[1-9])\\)", "Ender Chest ✦ (3/9)");
    /** Source: Skysoft StorageOverlayController.kt backpackTitlePattern, no example strings; UNVERIFIED (ours) */
    public static final TextPattern STAR_PACK = TextPattern.anchored("menu.storage.backpack_star", "Backpack",
            "\\S.* Backpack ✦ \\(Slot #(?<slot>[1-9][0-9]?)\\)", "Jumbo Backpack ✦ (Slot #3)");
    /** Source: Skyblocker BackpackPreview.java BACKPACK_SIZE_PATTERN, no example strings; UNVERIFIED (ours) */
    public static final TextPattern SLOTS = TextPattern.of("menu.storage.backpack_slots",
            "(?i)(?:this )?backpack has (?<slots>9|18|27|36|45) slots\\.?", "This backpack has 27 slots.");
    /** Source: Skysoft StorageOverlayChat.kt, no example strings; UNVERIFIED */
    public static final TextPattern REMOVED = TextPattern.anchored("chat.storage.backpack_removed", "Removed backpack",
            "Removed backpack from slot (?<slot>[1-9]|1[0-8])!", "Removed backpack from slot 3!");
    public static final List<TextPattern> ALL = List.of(OVERVIEW, ENDER, BACKPACK, RIFT, STAR_ENDER, STAR_PACK, SLOTS, REMOVED);
}
