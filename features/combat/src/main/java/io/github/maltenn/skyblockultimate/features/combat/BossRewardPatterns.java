package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** The Boss Collections menus. Other collections use the same titles, so the boss is always named. */
final class BossRewardPatterns {
    private BossRewardPatterns() {}

    private static final String BOSS = "(?<boss>Bonzo|Scarf|The Professor|Thorn|Livid|Sadan|Necron|Kuudra)";

    /** Source: live recording 2026-12-14, SkyHanni DungeonApi.kt boss.collections.inventory; VERIFIED */
    static final TextPattern OVERVIEW = TextPattern.of("menu.combat.boss_collections", "Boss Collections", "Boss Collections");
    /** Source: live recording 2026-12-14; VERIFIED */
    static final TextPattern COLLECTION = TextPattern.of("menu.combat.boss_collection", BOSS + " Collection",
            "Kuudra Collection", "The Professor Collection", "Bonzo Collection");
    /** Source: live recording 2026-12-14; VERIFIED */
    static final TextPattern REWARDS = TextPattern.of("menu.combat.boss_collection_rewards",
            BOSS + " (?<tier>[IVX]+) Rewards", "Kuudra I Rewards");
    /** A boss or one of its tiers. The tier is missing before the first one. Source: live recording 2026-12-14; VERIFIED */
    static final TextPattern ICON = TextPattern.of("menu.combat.boss_collection_icon", BOSS + "(?: (?<tier>[IVX]+))?",
            "Kuudra I", "Bonzo", "The Professor");
    /** Source: live recording 2026-12-14; singular from SkyHanni CFInventory.kt (the same sentence); VERIFIED */
    static final TextPattern UNCLAIMED = TextPattern.anchored("menu.combat.boss_collection_unclaimed", "unclaimed reward",
            "You have (?<count>\\d{1,3}) unclaimed rewards?!", "You have 3 unclaimed rewards!", "You have 1 unclaimed reward!");

    static final List<TextPattern> ALL = List.of(OVERVIEW, COLLECTION, REWARDS, ICON, UNCLAIMED);
}
