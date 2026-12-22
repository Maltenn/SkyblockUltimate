package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Plain labels used outside the individual menu and chat readers. */
final class ForagingPatterns {
    private ForagingPatterns() {}

    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern HEART = TextPattern.of("menu.foraging.hotf_heart",
            "Heart of the Forest", "Heart of the Forest");
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern RESET = TextPattern.of("menu.foraging.hotf_reset",
            "Reset(?: .*)?", "Reset Heart of the Forest");
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern SWEEP = TextPattern.of("menu.foraging.sweep_perk", "Sweep", "Sweep");
    /** Source: no reference (HotF menu buttons); UNVERIFIED */
    static final TextPattern FILLER = TextPattern.of("menu.foraging.hotf_filler",
            ".*Heart of the Forest.*|Tier .*|HotF Locked|Go Back|Back|Close|(?:Next|Previous)(?: Page)?",
            "Tier 2", "HotF Locked", "Next Page", "Go Back");
    /** Source: no reference (item name; the item id HUNTING_TOOLKIT is checked first); UNVERIFIED */
    static final TextPattern TOOLKIT = TextPattern.of("item.foraging.hunting_toolkit",
            ".*Hunting Toolkit.*", "Hunting Toolkit");
    /** Source: SkyHanni HuntrapMisclickPrevention.kt, Skyblocker HuntingMenu.java; OBSERVED */
    static final TextPattern TOOLKIT_TITLE = TextPattern.of("menu.hunting_toolkit.title",
            "Hunting Toolkit(?: .*)?", "Hunting Toolkit");
    /** Source: SkyHanni HuntrapMisclickPrevention.kt; OBSERVED */
    static final TextPattern TRAP_EMPTY = TextPattern.of("menu.hunting_toolkit.trap_empty",
            ".*\\bStatus: *EMPTY\\b.*", "Status: EMPTY", "• Status: EMPTY");
    /** Source: SkyHanni ShulkerFinder.kt, SkyHanni BirriesHighlighter.kt, Skysoft LotumHelper.kt; OBSERVED */
    static final TextPattern CRITTER = TextPattern.of("foraging.critter.name",
            "(?i)(?<kind>Birries|Hideonleaf|Hideonsun|Lotum)(?: Shards?)?",
            "Birries", "Hideonleaf", "Hideonsun Shards", "Lotum", "Lotum Shard");
    /** Source: Skysoft LotumHelper.kt (word only); OBSERVED */
    static final TextPattern LOTUM_TAG = TextPattern.of("foraging.critter.lotum_tag",
            ".*\\bLotum\\b(?!\\s+Shards?\\b).*", "Lotum");
    /**
     * Source: no reference reads sack rows by wood name (names seen in SkyHanni BingoNextStepHelper.kt and
     * ReplaceRomanNumerals.kt). The live recording of 2026-12-14 shows Oak Log and Enchanted Oak Log
     * sack rows; the Galatea woods (Fig, Mangrove) are not captured yet; UNVERIFIED
     */
    static final TextPattern WOOD = TextPattern.of("foraging.wood.name",
            "(?i)(?<enchanted>Enchanted )?(?<wood>" + Woods.ALL.stream().map(Woods.Wood::name)
                    .collect(java.util.stream.Collectors.joining("|")) + ") (?:Log|Wood)",
            "Oak Wood", "Enchanted Dark Oak Log", "Fig Log", "Mangrove Log", "Helix Log",
            // Live recording 2026-12-14: sack hover rows "+610 Oak Log (Foraging Sack, Foraging Sack)".
            "Oak Log", "Enchanted Oak Log");
    /** Source: Skyblocker LassoHud.java; OBSERVED */
    static final TextPattern STAMINA = TextPattern.of("foraging.lasso.stamina",
            " {8,64}", " ".repeat(20));
}
