package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import java.util.List;

final class StoragePatterns {
    private StoragePatterns() {}

    /** Source: Skyblocker BackpackPreview.java; OBSERVED */
    static final TextPattern OVERVIEW = TextPattern.anchored("menu.storage.overview", "Storage",
            "Storage", "Storage");
    /** Source: SkyHanni StorageApi.kt; OBSERVED */
    static final TextPattern ENDER = StorageStock.ENDER;
    /** Source: SkyHanni StorageApi.kt, ChestValue.kt (the star); OBSERVED */
    static final TextPattern BACKPACK = StorageStock.BACKPACK;
    /** Source: SkyHanni StorageApi.kt; OBSERVED */
    static final TextPattern RIFT = TextPattern.anchored("menu.storage.rift_page", "Rift Storage",
            "Rift Storage(?: \\((?<page>[1-9][0-9]?)/(?<pages>[1-9][0-9]?)\\))?", "Rift Storage (1/2)", "Rift Storage");
    /** Source: SkyHanni ChestValue.kt, live recording 2026-12-14; OBSERVED */
    static final TextPattern VAULT = StorageStock.VAULT;
    /** Source: SkyHanni HuntrapMisclickPrevention.kt; SkyOcean GalateaItemStorage.kt; OBSERVED */
    static final TextPattern TOOLKIT = TextPattern.anchored("menu.storage.hunting_toolkit", "Hunting Toolkit",
            "Hunting Toolkit(?: .*)?", "Hunting Toolkit");
    /** Source: SkyOcean GalateaItemStorage.kt, which looks for the word only; whole title UNVERIFIED (no reference) */
    static final TextPattern HUNTAXE = TextPattern.of("menu.storage.huntaxe", "(?!.*Recipe)(?:.* )?Huntaxe(?: .*)?", "Huntaxe");
    /**
     * Below the arrow of a vault opened from a player's profile, which has the same title. Your own, opened at the
     * Banker, has no buttons. Source: live recording 2026-12-14; OBSERVED
     */
    static final TextPattern VISITED = StorageStock.VISITED;
    static final List<TextPattern> ALL = List.of(OVERVIEW, ENDER, BACKPACK, RIFT, VAULT, VISITED, TOOLKIT, HUNTAXE);
}
