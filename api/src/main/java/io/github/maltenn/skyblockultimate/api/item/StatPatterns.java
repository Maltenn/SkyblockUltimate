package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Shared item stat reader. The domain catalogue owns registration. */
@Experimental
public final class StatPatterns {
    private StatPatterns() {}

    /** Extra values in brackets: hot potato, reforge, gem and dungeon bonuses. */
    private static final String BONUSES = "(?<bonus>(?: [(\\[][+-][^)\\]]*[)\\]])*)";

    /** Source: Skyblocker ItemUtilsTest.java (captured Dark Claymore, Crimson Chestplate), SkyHanni ToolTooltipTweaks.kt, ItemUtilsTest.kt; OBSERVED */
    public static final TextPattern STAT = TextPattern.of("item.lore.stat",
            "(?<name>[A-Z][A-Za-z']*(?: [A-Z][A-Za-z']*){0,3}): (?<value>[+-][0-9][0-9,]*(?:\\.[0-9]+)?[%s]?)" + BONUSES,
            "Damage: +580 (+30) (+3,339)", "Strength: +517 (+30) [+5] (+220) (+32) (+3,194.1)",
            "Bonus Attack Speed: +50% (+77.5%)", "Farming Fortune: +73 (+30) (+8)", "Bonus Pest Chance: +2%",
            "Mining Speed: +1,810 [+50] (+60) (+100)", "Farming Fortune: +88.5 (+8)", "Wheat Fortune: +4",
            "Crit Chance: +15% (+15%)", "Health Regen: +10");

    /** The first line of a pickaxe, drill or gauntlet. Source: live recording 2026-12-14; OBSERVED */
    public static final TextPattern BREAKING_POWER = TextPattern.of("item.lore.breaking_power",
            "Breaking Power (?<value>[0-9]{1,3})", "Breaking Power 10", "Breaking Power 3");

    /** Source: Skyblocker ItemUtilsTest.java, SkyHanni FarmingFortuneDisplay.kt; OBSERVED */
    public static final TextPattern SET_BONUS = TextPattern.of("item.lore.set_bonus",
            "(?<kind>Full Set|Tiered) Bonus: (?<name>.+?)(?: \\((?<worn>[0-9])/(?<total>[0-9])\\))?",
            "Full Set Bonus: Witherborn (0/4)", "Tiered Bonus: Arcane Vision (0/4)", "Tiered Bonus: Dominus (0/4)",
            "Tiered Bonus: Hydra Strike (0/4)");
}
