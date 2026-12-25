package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PowerStonePatterns {
    private PowerStonePatterns() {}

    /** Source: SkyHanni PowerStoneGuideFeatures.kt; OBSERVED */
    static final TextPattern STONE_HEADER = TextPattern.of(
            "menu.power_stones.stone_header",
            "Power stone:",
            "Power stone:");

    /** Source: live recording 2026-12-14 (Select Power Stone, the picker of a loadout); VERIFIED there */
    static final TextPattern STATS_HEADER = TextPattern.of(
            "menu.power_stones.stats_header",
            "Stats:",
            "Stats:");

    /** Source: live recording 2026-12-14 (Select Power Stone, the picker of a loadout); VERIFIED there */
    static final TextPattern UNIQUE_HEADER = TextPattern.of(
            "menu.power_stones.unique_header",
            "Unique Power Bonus:",
            "Unique Power Bonus:");

    /** Source: live recording 2026-12-14 (Select Power Stone, the picker of a loadout); VERIFIED there. The minus: NotEnoughUpdates-REPO items/VITAMIN_LIFE.json */
    static final TextPattern STAT_LINE = TextPattern.of(
            "menu.power_stones.stat_line",
            "\\+?(?<amount>(?:(?<=\\+)|-)\\d+(?:,\\d{3})*(?:\\.\\d+)?)%? *(?<icon>[^\\w\\s+%])? *(?<name>[A-Z][A-Za-z ]{1,30})",
            "+325.47\uE010 Health", "+743.93 Crit Damage", "+100\uE008 Defense", "-324\uE010 Health", "+3.35 ❤ Health", "+1,234.5% Crit Damage");

    /** Source: live recording 2026-12-14 (Select Power Stone, the picker of a loadout); VERIFIED there ("Master Stone Power"). The form without Stone has no reference */
    static final TextPattern TIER = TextPattern.of(
            "menu.power_stones.tier",
            "(?<tier>Starter|Intermediate|Advanced|Master|Grandiose|Marvelous) (?:Stone )?Power",
            "Grandiose Stone Power", "Master Stone Power", "Advanced Stone Power", "Starter Power", "Intermediate Power");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern SELECT_HINT = TextPattern.of(
            "menu.power_stones.select_hint",
            "Click to select power!",
            "Click to select power!");

    /**
     * Source: SkyHanni MaxwellApi.kt gui.thaumaturgy.magicalpower ("Total: 419 Accessory Power"); OBSERVED.
     * "You have: 1,290 Magical Power" is in the live recording 2026-12-14 (Select Power Stone).
     */
    static final TextPattern READ_MP = TextPattern.of(
            "menu.power_stones.read_mp",
            "(?:Total|You have): (?<mp>\\d{1,3}(?:,\\d{3})*|\\d+) (?:Magical|Accessory) Power",
            "Total: 419 Accessory Power", "Total: 1,263 Accessory Power",
            "You have: 0 Magical Power", "You have: 1,263 Magical Power", "You have: 419 Accessory Power");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern COMBAT_REQUIRED = TextPattern.of(
            "menu.power_stones.combat_required",
            "Combat level required: (?<level>[IVXL]+|\\d{1,2})",
            "Combat level required: XXV", "Combat level required: 15");

    static final List<TextPattern> ALL = List.of(STONE_HEADER, STATS_HEADER, UNIQUE_HEADER, STAT_LINE,
            TIER, SELECT_HINT, READ_MP, COMBAT_REQUIRED);
}
