package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class AttributePatterns {
    private AttributePatterns() {}

    private static final String PAGE = "(?:\\((?<page>[1-9]\\d{0,2})/(?<pages>[1-9]\\d{0,2})\\) )?";
    private static final String WORDS = "[\\p{L}0-9][\\p{L}0-9 '’&.\\-]{0,59}?";
    private static final String NUMBER = "(?:\\d{1,9}|\\d{1,3}(?:,\\d{3}){1,2})";
    private static final String ICON = "(?:[\\uE000-\\uF8FF] )?";
    private static final String GAIN = ICON + "\\+(?<count>" + NUMBER + ") (?<name>" + WORDS
            + ") Attribute \\(Level ";

    /** Source: SBU 2026-12-14-menus tick 16874, 16990, 17127; SkyHanni AttributeShardsData.kt attribute-menu, Skyblocker AttributeLevelHelper.java, SBO AttributeMenuReader.kt; VERIFIED */
    static final TextPattern TITLE = TextPattern.of("menu.attribute_menu.title",
            PAGE + "Attribute Menu",
            "Attribute Menu",
            "(1/3) Attribute Menu",
            "(11/13) Attribute Menu",
            "(1/12) Attribute Menu",
            "(12/12) Attribute Menu");

    /** Source: SBU 2026-12-14-menus tick 16874, 16937, 16990; SkyHanni AttributeShardsData.kt name.colorless, Skyblocker AttributeLevelHelper.java, SBO AttributeMenuReader.kt NAME_LEVEL; VERIFIED */
    static final TextPattern NAME = TextPattern.of("menu.attribute_menu.name",
            "(?<name>" + WORDS + ")(?: (?<level>I{1,3}|IV|VI{0,3}|IX|X))?",
            "Nature Elemental",
            "Berry Eater IX",
            "Essence of Ice I",
            "Nature Elemental X",
            "Cookie Eater VI",
            "Echo of Elemental III",
            "Queenly Echo",
            "Reptiloid");

    /** Source: SBU 2026-12-14-menus tick 16874 through 16990; VERIFIED */
    static final TextPattern CATEGORY = TextPattern.of("menu.attribute_menu.category",
            "(?<category>Global|Combat|Hunting|Fishing|Foraging|Farming|Mining|Taming|Enchanting|Alchemy)",
            "Global",
            "Combat",
            "Hunting",
            "Fishing",
            "Foraging",
            "Farming",
            "Mining",
            "Taming",
            "Enchanting",
            "Alchemy");

    /** Source: SBU 2026-12-14-menus tick 16874; SkyHanni UtilsPatterns.kt attribute.shard.source, Skyblocker AttributesDebug.java SOURCE_PATTERN, Skysoft AttributeShardItemReader.kt; VERIFIED */
    static final TextPattern SOURCE = TextPattern.of("menu.attribute_menu.source",
            "Source: (?<shard>" + WORDS + ") Shard \\((?<letter>[CUREL])(?<number>\\d{1,4})\\)",
            "Source: Drowned Shard (R18)",
            "Source: Barbarian Duke X Shard (E27)",
            "Source: Galaxy Fish Shard (L41)",
            "Source: Starborn Shard (L44)",
            "Source: Sea Archer Shard (C14)",
            "Source: Bogged Shard (C14)",
            "Source: Grove Shard (C1)",
            "Source: End Stone Protector Shard (L9)",
            "Source: Timestalk Clone Shard (L57)",
            "Source: Verdant Shard (C11)");

    /** Source: SBU 2026-12-14-menus tick 16874, 16937; SBO AttributeMenuReader.kt LEVEL_LINE; VERIFIED */
    static final TextPattern LEVEL = TextPattern.of("menu.attribute_menu.level",
            "Attribute Level: (?<level>10|[0-9])(?: (?<max>\\(MAX!\\)))?",
            "Attribute Level: 10 (MAX!)",
            "Attribute Level: 6",
            "Attribute Level: 3");

    /** Source: SBU 2026-12-14-menus tick 16927, 16937, 16990; VERIFIED */
    static final TextPattern TO_MAX = TextPattern.of("menu.attribute_menu.to_max",
            "Syphon (?<count>" + NUMBER + ") (?:shards?|more) to max!",
            "Syphon 27 shards to max!",
            "Syphon 17 shards to max!",
            "Syphon 24 more to max!",
            "Syphon 64 more to max!",
            "Syphon 1 shard to max!");

    /** Source: SBU 2026-12-14-menus tick 16874; SkyHanni AttributeShardsData.kt state.colorless, Skysoft AttributeShardItemReader.kt (No observed); VERIFIED */
    static final TextPattern ENABLED = TextPattern.of("menu.attribute_menu.enabled",
            "Enabled: (?<state>(?i:Yes|No|On|Off|Enabled|Disabled))",
            "Enabled: Yes",
            "Enabled: No");

    /** Source: SBU 2026-12-14-menus tick 16981; VERIFIED */
    static final TextPattern NO_SYPHON = TextPattern.of("menu.attribute_menu.no_syphon",
            "This Shard cannot be Syphoned!",
            "This Shard cannot be Syphoned!");

    /** Source: SBU 2026-12-14-menus tick 16874; VERIFIED */
    static final TextPattern SUMMARY = TextPattern.of("menu.attribute_menu.summary",
            "(?:Attributes (?=Found|Maxed)|Total (?=XP))(?<what>Found|Maxed|XP): (?<have>" + NUMBER
                    + ")/(?<all>" + NUMBER + ")",
            "Attributes Found: 317/325",
            "Attributes Maxed: 314/325",
            "Total XP: 3154/3250");

    /** Source: SBU 2026-12-14-menus tick 16874, 17127; VERIFIED */
    static final TextPattern FILTER = TextPattern.of("menu.attribute_menu.filter",
            "▶ (?<option>[a-zA-Z]{2,20})",
            "▶ None",
            "▶ Combat");

    /** Source: SBU 2026-12-14-menus tick 16874; SBO MenuGuide.kt (OFF inferred); VERIFIED */
    static final TextPattern ADVANCED = TextPattern.of("menu.attribute_menu.advanced",
            "Toggled: (?<state>ON|OFF)",
            "Toggled: ON",
            "Toggled: OFF");

    /** Source: SkyHanni AttributeShardsData.kt advanced.mode.colorless, Skysoft AttributeShardCatalog.kt; OBSERVED */
    static final TextPattern ADVANCED_LOCKED = TextPattern.of("menu.attribute_menu.advanced_locked",
            "Advanced Mode unlocked at (?<count>" + NUMBER + ")",
            "Advanced Mode unlocked at 30");

    /** Source: live recording 2026-12-14; SkyHanni AttributeShardsData.kt inventory.attributeshards.bazaar.shards.inventory; VERIFIED */
    static final TextPattern BAZAAR = TextPattern.of("menu.bazaar_shards.title",
            PAGE + "Oddities ➜ Shards",
            "Oddities ➜ Shards",
            "(1/3) Oddities ➜ Shards",
            "(12/12) Oddities ➜ Shards");

    /** Source: SkyHanni AttributeShardsData.kt chat.syphoned.colorless, Skysoft AttributeShardCatalog.kt, SBO AttributeMenuReader.kt SYPHONED; OBSERVED */
    static final TextPattern SYPHONED = TextPattern.anchored("chat.attribute.syphoned", "Attribute (Level",
            GAIN + "(?<level>[0-9])\\) - (?<need>" + NUMBER + ") more to upgrade!",
            "+1 Arthropod Ruler Attribute (Level 1) - 2 more to upgrade!",
            "+1 Arthropod Ruler Attribute (Level 2) - 3 more to upgrade!",
            "+2 Essence of Ice Attribute (Level 2) - 1 more to upgrade!",
            "+6 Ender Ruler Attribute (Level 3) - 3 more to upgrade!",
            "+1 Nature Elemental Attribute (Level 2) - 5 more to upgrade!");

    /** Source: SkyHanni AttributeShardsData.kt chat.syphoned.maxed.colorless, Skysoft AttributeShardCatalog.kt; OBSERVED */
    static final TextPattern SYPHONED_MAXED = TextPattern.anchored("chat.attribute.syphoned_maxed", "MAXED",
            GAIN + "(?<level>10)\\) MAXED",
            "+43 Essence of Ice Attribute (Level 10) MAXED");

    /** Source: SkyHanni AttributeShardsData.kt chat.and.more.colorless, SBO AttributeMenuReader.kt MORE; OBSERVED */
    static final TextPattern MORE = TextPattern.anchored("chat.attribute.more", "more...",
            ICON + "and (?<count>" + NUMBER + ") more\\.\\.\\.",
            "and 7 more...");

    /** Source: SkyHanni AttributeShardsData.kt chat.enabled.colorless, Skysoft AttributeShardCatalog.kt; OBSERVED */
    static final TextPattern CHAT_ENABLED = TextPattern.anchored("chat.attribute.enabled", "is now",
            ICON + "(?<name>" + WORDS + ") is now enabled!",
            "Nature Elemental is now enabled!");

    /** Source: SkyHanni AttributeShardsData.kt chat.disabled.colorless, Skysoft AttributeShardCatalog.kt; OBSERVED */
    static final TextPattern CHAT_DISABLED = TextPattern.anchored("chat.attribute.disabled", "is now",
            ICON + "(?<name>" + WORDS + ") is now disabled!",
            "Nature Elemental is now disabled!");

    static final List<TextPattern> ALL = List.of(TITLE, NAME, CATEGORY, SOURCE, LEVEL, TO_MAX, ENABLED,
            NO_SYPHON, SUMMARY, FILTER, ADVANCED, ADVANCED_LOCKED, BAZAAR,
            SYPHONED, SYPHONED_MAXED, MORE, CHAT_ENABLED, CHAT_DISABLED);
}
