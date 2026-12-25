package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Set;

final class NavPatterns {
    /** Source: Skyblocker QuickNavigationConfig.java, SkyHanni StorageApi.kt; OBSERVED */
    static final TextPattern STORAGE = TextPattern.anchored("menu.quicknav.storage", "Storage",
            "(?:Rift )?Storage(?: \\((?<page>\\d+)/\\d+\\))?", "Storage", "Rift Storage", "Rift Storage (1/2)");
    /** Source: SkyHanni StorageApi.kt; OBSERVED */
    static final TextPattern ENDER = TextPattern.anchored("menu.quicknav.ender_chest", "Ender Chest",
            "Ender Chest(?: \\(\\d+/\\d+\\))?", "Ender Chest", "Ender Chest (1/9)", "Ender Chest (2/9)");
    /** Source: SkyHanni StorageApi.kt, ChestValue.kt (the star); OBSERVED */
    static final TextPattern BACKPACK = TextPattern.anchored("menu.quicknav.backpack", "Backpack",
            "\\S.* Backpack(?: ✦)? \\(Slot #\\d+\\)", "Jumbo Backpack (Slot #2)", "Small Backpack ✦ (Slot #9)");
    /** Source: Skyblocker NewYearCakesHelper.java, QuickNavigationConfig.java; OBSERVED */
    static final TextPattern SEARCH = TextPattern.anchored("menu.quicknav.auction_search", "Auctions: ",
            "Auctions: \"(?<query>.+)\"", "Auctions: \"New Year Cake\"");
    static final List<TextPattern> ALL = List.of(STORAGE, ENDER, BACKPACK, SEARCH);

    boolean matches(Set<String> keys, String title) {
        if (keys.isEmpty()) return false;
        for (var p : ALL) {
            if (keys.contains(p.key().value()) && p.compiled().matcher(title).matches()) return true;
        }
        return false;
    }
}
