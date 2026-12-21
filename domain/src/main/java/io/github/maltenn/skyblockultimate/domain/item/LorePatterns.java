package io.github.maltenn.skyblockultimate.domain.item;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

/**
 * The lines of an item's lore our tooltip lays out: statistics, abilities, set bonuses, gem slots,
 * fuel and pet progress. Examples are lore captured from the live server by the reference mods'
 * own tests. A line nothing here matches is ordinary text.
 */
public final class LorePatterns {
    private LorePatterns() {
    }

    /** Extra values in brackets: hot potato, reforge, gem and dungeon bonuses. */
    private static final String BONUSES = "(?<bonus>(?: [(\\[][+-][^)\\]]*[)\\]])*)";

    /** Source: Skyblocker ItemUtilsTest.java (captured Dark Claymore, Crimson Chestplate), SkyHanni ToolTooltipTweaks.kt, ItemUtilsTest.kt; OBSERVED */
    public static final TextPattern STAT = TextPattern.of("item.lore.stat",
            "(?<name>[A-Z][A-Za-z']*(?: [A-Z][A-Za-z']*){0,3}): (?<value>[+-][0-9][0-9,]*(?:\\.[0-9]+)?[%s]?)" + BONUSES,
            "Damage: +580 (+30) (+3,339)", "Strength: +517 (+30) [+5] (+220) (+32) (+3,194.1)",
            "Bonus Attack Speed: +50% (+77.5%)", "Farming Fortune: +73 (+30) (+8)", "Bonus Pest Chance: +2%",
            "Mining Speed: +1,810 [+50] (+60) (+100)", "Farming Fortune: +88.5 (+8)", "Wheat Fortune: +4",
            "Crit Chance: +15% (+15%)", "Health Regen: +10");
    /** Source: Skyblocker ItemUtilsTest.java, SkyHanni ItemUtilsTest.kt; OBSERVED */
    public static final TextPattern GEAR_SCORE = TextPattern.of("item.lore.gear_score",
            "Gear Score: (?<value>[0-9,]+)(?: \\((?<max>[0-9,]+)\\))?", "Gear Score: 1561 (5000)", "Gear Score: 615");
    /**
     * The row of gem slots; SkyHanni's captured dungeon sword writes it after a "Gemstones:" label.
     * Source: Skyblocker ItemUtilsTest.java, SkyHanni ItemUtilsTest.kt; OBSERVED
     */
    public static final TextPattern GEM_SLOTS = TextPattern.of("item.lore.gem_slots",
            "(?:Gemstones: )?\\[[^\\w\\s]{1,2}](?: \\[[^\\w\\s]{1,2}])*", "[❁] [❁]", "[⸕] [☘] [✦]", "[⚔] [⚔]", "[☤] [⚔]",
            "Gemstones: [✎] [⚔]");
    /**
     * The click is RIGHT CLICK, LEFT CLICK, SNEAK RIGHT CLICK or SNEAK LEFT CLICK; some abilities name none.
     * Source: Skyblocker ItemAbility.java, ItemUtilsTest.java; OBSERVED
     */
    public static final TextPattern ABILITY = TextPattern.of("item.lore.ability",
            "(?:⦾ )?Ability: (?<name>.+?)(?: {1,2}(?<key>[A-Z]{4,}(?: [A-Z]+)*))?",
            "Ability: Wither Impact  RIGHT CLICK", "Ability: Mining Speed Boost  RIGHT CLICK", "Ability: Party Time!",
            "⦾ Ability: Wither Impact  RIGHT CLICK");
    /** Source: Skyblocker ItemUtilsTest.java, SkyHanni FarmingFortuneDisplay.kt; OBSERVED */
    public static final TextPattern SET_BONUS = TextPattern.of("item.lore.set_bonus",
            "(?<kind>Full Set|Tiered) Bonus: (?<name>.+?)(?: \\((?<worn>[0-9])/(?<total>[0-9])\\))?",
            "Full Set Bonus: Witherborn (0/4)", "Tiered Bonus: Arcane Vision (0/4)", "Tiered Bonus: Dominus (0/4)",
            "Tiered Bonus: Hydra Strike (0/4)");
    /**
     * Current lore ends the cost with the intelligence glyph U+E003 (live recording 2026-12-14).
     * Source: Skyblocker ItemAbility.java, ItemUtilsTest.java; live recording 2026-12-14; OBSERVED
     */
    public static final TextPattern MANA_COST = TextPattern.of("item.lore.mana_cost",
            "Mana Cost: (?<mana>[0-9][0-9,]*)(?: ?[✎\\x{e003}])?", "Mana Cost: 150", "Mana Cost: 100", "Mana Cost: 20\uE003");
    /** Source: Skyblocker ItemAbility.java, ItemUtilsTest.java; live recording 2026-12-14 (per-stack form); OBSERVED */
    public static final TextPattern COOLDOWN = TextPattern.of("item.lore.cooldown",
            "Cooldown: (?<seconds>[0-9]+\\.?[0-9]*)s(?: \\(per [^)]{1,40}\\))?", "Cooldown: 120s", "Cooldown: 0.5s",
            "Cooldown: 2s (per \uE02F Bloodfrenzy)");
    /** A drill's tank. Source: Skyblocker ItemUtils.java, ItemUtilsTest.java; OBSERVED */
    public static final TextPattern FUEL = TextPattern.of("item.lore.fuel",
            "Fuel: (?<current>[0-9][0-9,]*)/(?<max>[0-9][0-9,.]*)(?<unit>[kKmM]?)", "Fuel: 5,395/10k", "Fuel: 1,234/3k");
    /** Source: SkyHanni PetStoragePatterns.kt; OBSERVED */
    public static final TextPattern PET_PROGRESS = TextPattern.of("item.lore.pet_progress",
            "Progress to Level (?<next>[0-9]+): (?<percent>[0-9.]+)%", "Progress to Level 52: 29.7%",
            "Progress to Level 2: 0%", "Progress to Level 69: 18.9%");
    /** Source: SkyHanni PetStoragePatterns.kt, Skyblocker ItemUtilsTest.java; OBSERVED */
    public static final TextPattern PET_MAX = TextPattern.of("item.lore.pet_max", "MAX LEVEL", "MAX LEVEL");
    /** Source: SkyHanni PetStoragePatterns.kt, Skyblocker ItemUtilsTest.java; OBSERVED */
    public static final TextPattern PET_XP = TextPattern.of("item.lore.pet_xp",
            "(?:▸ )?(?<current>[0-9][0-9,.]*[kM]?)(?:/(?<max>[0-9][0-9,.]*[kM]?)| XP)",
            "2,877.5/9.7k", "33,915/179.7k", "0/660", "931,886.2/1.4M", "▸ 25,353,248 XP", "▸ 29,079,797 XP");
    /**
     * The stars after an item's name. Without colours a Crimson piece shows at most five stars:
     * its sixth to tenth star only recolour them, so count stars from the item data, not from here.
     * Source: Skyblocker ItemUtilsTest.java, ShowOffFilterTest.java, SkyHanni ItemStars.kt; OBSERVED
     */
    public static final TextPattern NAME_STARS = TextPattern.of("item.name_stars",
            "(?<name>.*?) ?(?<stars>✪{1,5})(?<master>[➊-➎])?", "Withered Dark Claymore ✪✪✪✪✪➎", "Heroic Astraea ✪✪✪✪✪➎",
            "Withered Hyperion ✪✪✪✪✪", "Ancient Necron's Chestplate ✪✪✪✪", "Ancient Terror Leggings ✪✪✪✪✪",
            "Renowned Burning Crimson Helmet ✪✪✪✪✪");
    /** The rule between an item's own lore and what a menu adds. Source: Skyblocker ItemUtilsTest.java; OBSERVED */
    public static final TextPattern SEPARATOR = TextPattern.of("item.lore.separator", "-{6,}", "-----------------");
    /**
     * Upper-case lore lines that look like a rarity line but are not one.
     * Source: SkyHanni UtilsPatterns.kt; OBSERVED
     */
    public static final TextPattern NOT_RARITY = TextPattern.of("item.lore.not_rarity", "RARE CROPS?", "RARE CROP", "RARE CROPS");

    public static void register(PatternCatalog catalog) {
        catalog.observed("Skyblocker ItemUtilsTest.java", STAT, GEAR_SCORE, GEM_SLOTS, SET_BONUS, NAME_STARS, SEPARATOR);
        catalog.observed("Skyblocker ItemAbility.java", ABILITY, MANA_COST, COOLDOWN);
        catalog.observed("Skyblocker ItemUtils.java", FUEL);
        catalog.observed("SkyHanni PetStoragePatterns.kt", PET_PROGRESS, PET_MAX, PET_XP);
        catalog.observed("SkyHanni UtilsPatterns.kt", NOT_RARITY);
    }
}
