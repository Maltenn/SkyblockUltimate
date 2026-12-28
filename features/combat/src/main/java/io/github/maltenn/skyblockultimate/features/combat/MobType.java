package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Locale;
import java.util.Optional;

/**
 * Order inferred from the alphabetical Hypixel SkyBlock mob sheet (default.json, U+E070–U+E086); Critter and Timid were added to the game later.
 * Anchors: SBO DianaMobDetect.kt (E07E Mythological), SkyHanni PestApi.kt (E07F/E018 Pest),
 * Skyblocker SkyBlockIcons.java and SkyHanni HideMobNames.kt (E084 Undead).
 * Name tags in our recordings of December 2026 confirm twelve of them. A second, independent list agrees on all 25:
 * Devonian's OldSymbols.kt numbers the icons 112 (Airborne) to 136 (Timid) above U+E000 in this order. That project is
 * GPL-3.0, so it was only compared: this table was inferred before and nothing here is taken from it.
 * Check the rest in playtest step mob_types.
 */
enum MobType {
    AIRBORNE("\uE070", "Airborne", "Air", "Gravity", false),
    ANIMAL("\uE071", "Animal", "Ani", null, false),
    AQUATIC("\uE072⚓", "Aquatic", "Aqua", "Impaling", false),
    ARCANE("\uE073♃", "Arcane", "Arc", null, false),
    ARTHROPOD("\uE074", "Arthropod", "Arth", "Bane of Arthropods", false),
    CONSTRUCT("\uE075", "Construct", "Cons", null, false),
    CUBIC("\uE076", "Cubic", "Cube", "Cubism", false),
    ELUSIVE("\uE077", "Elusive", "Elus", null, false),
    ENDER("\uE078", "Ender", "End", "Ender Slayer", false),
    FROZEN("\uE079", "Frozen", "Froz", null, false),
    GLACIAL("\uE07A", "Glacial", "Glac", "Needs a pickaxe or drill", false),
    HUMANOID("\uE07B", "Humanoid", "Hum", null, false),
    INFERNAL("\uE07C", "Infernal", "Inf", "Smoldering", false),
    MAGMATIC("\uE07D", "Magmatic", "Mag", null, false),
    MYTHOLOGICAL("\uE07E✿", "Mythological", "Myth", null, true),
    PEST("\uE07F\uE018", "Pest", "Pest", "Needs a vacuum", true),
    SHIELDED("\uE080", "Shielded", "Shld", null, false),
    SKELETAL("\uE081", "Skeletal", "Skel", "Smite", false),
    SPOOKY("\uE082", "Spooky", "Spky", null, false),
    SUBTERRANEAN("\uE083", "Subterranean", "Sub", null, false),
    UNDEAD(io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns.UNDEAD, "Undead", "Und", "Smite", true),
    WITHER("\uE085", "Wither", "Wthr", "Smite", false),
    WOODLAND("\uE086", "Woodland", "Wood", "Woodsplitter · axe", false),
    CRITTER("\uE087", "Critter", "Crit", null, false),
    TIMID("\uE088", "Timid", "Tim", null, false);

    private final String glyphs;
    private final String longName;
    private final String shortName;
    private final Optional<String> enchant;
    private final boolean anchored;

    MobType(String glyphs, String longName, String shortName, String enchant, boolean anchored) {
        this.glyphs = glyphs;
        this.longName = longName;
        this.shortName = shortName;
        this.enchant = Optional.ofNullable(enchant);
        this.anchored = anchored;
    }

    String id() { return name().toLowerCase(Locale.ROOT); }
    String longName() { return longName; }
    String shortName() { return shortName; }
    Optional<String> enchant() { return enchant; }
    String glyphs() { return glyphs; }
    boolean anchored() { return anchored; }

    private static final MobType[] TYPES = values();

    /** By its name in any case. */
    static Optional<MobType> named(String name) {
        for (MobType type : TYPES) {
            if (type.name().equalsIgnoreCase(name)) return Optional.of(type);
        }
        return Optional.empty();
    }

    static Optional<MobType> of(int codePoint) {
        for (MobType type : TYPES) {
            if (type.glyphs.indexOf(codePoint) >= 0) return Optional.of(type);
        }
        return Optional.empty();
    }
}
