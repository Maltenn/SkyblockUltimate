package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Plain text shared by the mining readers. */
final class MiningPatterns {
    private MiningPatterns() {}

    /** Source: SkyHanni MiningApi.kt; OBSERVED */
    static final TextPattern GLACITE = TextPattern.of("area.mining.glacite",
            "(?i)Glacite Tunnels|Great Glacite Lake", "Glacite Tunnels", "Great Glacite Lake");

    /** Source: SkyHanni MiningApi.kt; OBSERVED */
    static final TextPattern CAMP = TextPattern.of("area.mining.camp", "Dwarven Base Camp", "Dwarven Base Camp");

    /** Source: SkyHanni IslandGraphs.kt (glacite area pattern); OBSERVED */
    static final TextPattern FOSSIL_CENTER = TextPattern.of("area.mining.fossil_center", "Fossil Research Center",
            "Fossil Research Center");

    /** Source: SkyHanni MiningApi.kt (area.minesofdivan); OBSERVED */
    static final TextPattern DIVAN = TextPattern.of("area.mining.mines_of_divan", "Mines of Divan", "Mines of Divan");

    /** The code of the shaft ends one sidebar line. Source: SkyHanni MineshaftDetection.kt; OBSERVED */
    static final TextPattern SHAFT = TextPattern.anchored("sidebar.mining.shaft_kind", "_",
            "(?:.* )?\\w*(?<code>(?:TOPA|SAPP|AMET|AMBE|JADE|TITA|UMBE|TUNG|FAIR|RUBY|ONYX|AQUA|CITR|PERI|JASP|OPAL|LITT)_[12CL])\\w*",
            "TOPA_1", "12/24/26 m2BC RUBY_C", "LITT_L");

    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern POWDER = TextPattern.of("tab.mining.powder",
            "(?i)\\s*(?<type>Mithril|Gemstone|Glacite)(?: Powder)?:\\s*(?<amount>[\\d,]+(?:\\.\\d+)?\\s*[kmb]?)\\s*",
            " Mithril: 99,918", " Gemstone: 37,670", "Glacite: 2.5k");

    /** Source: SkyHanni TunnelsMaps.kt; OBSERVED */
    static final TextPattern COLLECTOR = TextPattern.of("tab.mining.collector",
            "(?i)(?<ore>Aquamarine|Citrine|Onyx|Peridot|Glacite|Tungsten|Umber)(?: Gemstone)? Collector",
            "Glacite Collector", "Tungsten Collector", "Umber Collector", "Peridot Gemstone Collector",
            "Aquamarine Gemstone Collector", "Citrine Gemstone Collector", "Onyx Gemstone Collector");

    /** Source: Skyblocker SkyMallFilter.java; OBSERVED */
    static final TextPattern BUFF_KIND = TextPattern.of("mining.sky_mall_kind",
            "(?i).*(?<kind>goblin|titanium|cooldown|powder|mining fortune|mining speed).*",
            "Gain +100⸕ Mining Speed.", "Gain +50☘ Mining Fortune.", "Gain +15% more Powder while mining.",
            "Gain +100\uE015 Mining Speed.", "Gain +100 Mining Speed.",
            "-20% Pickaxe Ability cooldowns.", "10x chance to find Golden and Diamond Goblins.", "Gain 5x Titanium drops.");

    /** Source: Skyblocker SkyMallFilter.java; OBSERVED */
    static final TextPattern COOLDOWN_CUT = TextPattern.of("mining.sky_mall_cooldown",
            "-(?<percent>\\d{1,2})% Pickaxe Ability cooldowns?\\.?", "-20% Pickaxe Ability cooldowns.");

    /** Source: Skyblocker CommsWidget.java; OBSERVED */
    static final TextPattern COMMISSION = TextPattern.of("tab.mining.commission",
            "(?<name>[^:]+):\\s*(?<state>DONE|\\d{1,3}(?:\\.\\d+)?%)",
            "Goblin Slayer: 40%", "Mithril Miner: 90.5%", "Titanium Miner: DONE");

    /** Source: Skyblocker ForgeWidget.java; OBSERVED */
    static final TextPattern FORGE = TextPattern.of("tab.mining.forge",
            "(?:Slot\\s*)?#?(?<slot>\\d{1,3})[).:]?\\s+(?<item>.+?)(?::\\s*|\\s+)(?<time>Ready!?|READY|COMPLETED?|(?:\\d+[dhms]\\s*)+)",
            "Slot 2: Refined Mithril Ready!", "1) Refined Diamond: 2h 5m", "2) Refined Mithril: Ready!",
            "1) Refined Diamond: Ready!", "3) Gemstone Mixture: 3h 59m 12s");

    /** Source: Skyblocker ForgeWidget.java; OBSERVED */
    static final TextPattern FREE = TextPattern.of("tab.mining.forge_free",
            "(?:Slot\\s*)?#?(?<slot>\\d{1,3})[).:]?\\s+(?:EMPTY|Empty|LOCKED|Locked|Unused)\\.?",
            "1) EMPTY", "2) LOCKED", "3) LOCKED");

    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern NUMBER = TextPattern.of("mining.number",
            "([\\d.,]+)\\s*([kKmMbB]?)", "99,918", "37,670", "2.5k", "1.2M", "1B");

    /** Source: Skyblocker ForgeWidget.java; OBSERVED */
    static final TextPattern DURATION = TextPattern.of("mining.duration",
            "(?:(\\d{1,9})d)?\\s*(?:(\\d{1,9})h)?\\s*(?:(\\d{1,9})m)?\\s*(?:(\\d{1,9})s)?", "1d 2h", "30m 2s", "45s");

    /** Source: SkyHanni MiningApi.kt (legacy formatting); OBSERVED */
    static final TextPattern COLOR = TextPattern.of("mining.color", "(?i)§[0-9a-fk-orx]", "§b", "§r");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern PITY_MENU = TextPattern.of("menu.mining.pity", "(?i).*pity.*", "Pity");

    /** Source: Skyblocker MetalDetector.java; OBSERVED */
    static final TextPattern KEEPER = TextPattern.of("mob.mining.keeper",
            "Keeper of (?<gem>Diamond|Gold|Emerald|Lapis)",
            "Keeper of Diamond", "Keeper of Gold", "Keeper of Emerald", "Keeper of Lapis");

    /** Source: Skyblocker WishingCompassSolver.java; OBSERVED */
    static final TextPattern SCENT = TextPattern.of("tab.mining.kings_scent",
            "\\s*King's Scent\\b.*", "King's Scent I", "King's Scent");

    /** Source: SkyHanni HotxPatterns.kt; OBSERVED */
    static final TextPattern BULLET = TextPattern.of("menu.mining.sky_mall_bullet",
            "\\s*(?:[■•●▪◆▸▶➜»*]\\s*|-\\s+)?(?<text>.+)",
            "■ Gain +100⸕ Mining Speed.", "■ Gain +100 Mining Speed.", "■ Gain +50☘ Mining Fortune.", "■ Gain +15% more Powder while mining.",
            " ■ -20% Pickaxe Ability cooldowns.", "■ 10x chance to find Golden and", "■ Gain 5x Titanium drops.");

    /** Source: Skysoft MiningAbilityCooldownDisplay.kt and Skyblocker PickobulusHelper.java; OBSERVED (minutes: no reference) */
    static final TextPattern ABILITY = TextPattern.of("tab.mining.ability",
            "(?<name>[^:]+):\\s*(?<state>(?i:Available|Ready)|[\\d dhms]+)",
            "Mining Speed Boost: Available", "Pickobulus: Available", "Pickobulus: 45s", "Pickobulus: 1m 2s");
}
