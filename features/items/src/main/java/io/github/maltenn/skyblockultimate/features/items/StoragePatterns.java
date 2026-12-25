package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class StoragePatterns {
    private StoragePatterns() {}

    /** Source: Skyblocker BackpackPreview.java; OBSERVED */
    static final TextPattern OVERVIEW = TextPattern.anchored("menu.storage.overview", "Storage",
            "Storage", "Storage");
    /** Source: SkyHanni StorageApi.kt; OBSERVED */
    static final TextPattern ENDER = TextPattern.anchored("menu.storage.ender_page", "Ender Chest",
            "Ender Chest(?: \\((?<page>[1-9][0-9]?)/(?<pages>[1-9][0-9]?)\\))?",
            "Ender Chest (2/9)", "Ender Chest (1/9)", "Ender Chest (4/5)", "Ender Chest");
    /** Source: SkyHanni StorageApi.kt, ChestValue.kt (the star); OBSERVED */
    static final TextPattern BACKPACK = TextPattern.anchored("menu.storage.backpack_page", "Backpack",
            "\\S.* Backpack(?: ✦)? \\(Slot #(?<slot>[1-9][0-9]?)\\)",
            "Jumbo Backpack (Slot #2)", "Jumbo Backpack (Slot #6)", "Jumbo Backpack (Slot #4)", "Small Backpack (Slot #12)",
            "Small Backpack ✦ (Slot #9)");
    /** Source: SkyHanni StorageApi.kt; OBSERVED */
    static final TextPattern RIFT = TextPattern.anchored("menu.storage.rift_page", "Rift Storage",
            "Rift Storage(?: \\((?<page>[1-9][0-9]?)/(?<pages>[1-9][0-9]?)\\))?", "Rift Storage (1/2)", "Rift Storage");
    /** Source: SkyHanni ChestValue.kt, recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern VAULT = TextPattern.anchored("menu.storage.vault", "Personal Vault",
            "Personal Vault", "Personal Vault");
    /** Source: SkyHanni HuntrapMisclickPrevention.kt; SkyOcean GalateaItemStorage.kt; OBSERVED */
    static final TextPattern TOOLKIT = TextPattern.anchored("menu.storage.hunting_toolkit", "Hunting Toolkit",
            "Hunting Toolkit(?: .*)?", "Hunting Toolkit");
    /** Source: SkyOcean GalateaItemStorage.kt, which looks for the word only; whole title UNVERIFIED (no reference) */
    static final TextPattern HUNTAXE = TextPattern.of("menu.storage.huntaxe", "(?!.*Recipe)(?:.* )?Huntaxe(?: .*)?", "Huntaxe");
    /**
     * Below the arrow of a vault opened from a player's profile, which has the same title. Your own, opened at the
     * Banker, has no buttons. Source: recording 2026-12-14_09-51-05; VERIFIED
     */
    static final TextPattern VISITED = TextPattern.anchored("menu.storage.vault_visited", "s Profile",
            "To .+'s Profile", "To Player1's Profile");
    static final List<TextPattern> ALL = List.of(OVERVIEW, ENDER, BACKPACK, RIFT, VAULT, VISITED, TOOLKIT, HUNTAXE);
}
