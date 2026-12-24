package io.github.maltenn.skyblockultimate.domain.sidebar;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.skyblock.MagmaPatterns;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

/**
 * The sidebar lines the reader understands, matched against cleaned text (see
 * {@link io.github.maltenn.skyblockultimate.domain.text.CleanText}) with surrounding spaces
 * removed. Every key can be corrected from the data repository.
 *
 * <p>Confidence: the wording of each line here also appears in the reference mods' own pattern
 * tests, so it is {@link Confidence#OBSERVED}; it becomes verified once one of our own
 * recordings contains it (docs/game-state.md).
 */
public final class SidebarPatterns {
    private static final String REFERENCE = "SkyHanni ScoreboardPattern.kt";

    static final TextPattern SEGMENTS = TextPattern.of("sidebar.combat.magma_bar",
            "(?:▎|§[0-9a-fk-orA-FK-OR])+", "▎".repeat(25),
            "§a" + "▎".repeat(5) + "§7" + "▎".repeat(20), "§a§7" + "▎".repeat(25),
            "§e" + "▎".repeat(20) + "§7" + "▎".repeat(5));

    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern SERVER = TextPattern.of(
            "sidebar.server",
            "(?<date>\\d{1,2}/\\d{1,2}/\\d{2}) (?<server>[mM]\\w+)",
            "12/14/26 m1A", "11/15/24 m10DH", "01/02/27 M24B");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern DATE = TextPattern.of(
            "sidebar.date",
            "(?<season>(?:Early |Late )?(?:Spring|Summer|Autumn|Winter)) (?<day>\\d{1,2})(?:st|nd|rd|th)?",
            "Summer 12", "Late Winter 14th", "Early Spring 13th", "Summer 1st", "Autumn 22nd", "Spring 3rd");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern TIME = TextPattern.of(
            "sidebar.time",
            "(?<time>\\d{1,2}:\\d{2} ?(?:am|pm))(?: ?[☀☽⚡☔])?",
            "1:00pm ⚡", "8:50am☔", "8:50am", "5:50am ☽", "10:40pm ☀");
    /** Source: SkyHanni ScoreboardPattern.kt; OBSERVED */
    public static final TextPattern AREA = TextPattern.of(
            "sidebar.area",
            "[⏣ф] (?<area>.+)",
            "⏣ Village", "ф Wizard Tower", "⏣ Your Island");
    /**
     * The area line as Hypixel sends it since late 2026: the location icon is no longer a text
     * character, so the line is just the name ("Your Island", "Plot - 12", "The Garden x8" with a
     * pest count). Only the line right after the time is read this way.
     * Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED
     */
    public static final TextPattern AREA_AFTER_TIME = TextPattern.of(
            "sidebar.area_after_time",
            "(?<area>[A-Z][^:]*?)(?: +x\\d+)?",
            "Your Island", "Village", "Plot - 12", "The Garden  x8", "Crimson Isle");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern PROFILE_MODE = TextPattern.of(
            "sidebar.profile_mode",
            "(?:[♲☀Ⓑ] (?<mode>Ironman|Stranded|Bingo)|SKYBLOCK ♲)",
            "SKYBLOCK ♲", "♲ Ironman", "☀ Stranded", "Ⓑ Bingo");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt, PurseApi.kt; VERIFIED */
    public static final TextPattern PURSE = TextPattern.of(
            "sidebar.purse",
            "(?:Purse|Piggy): (?<coins>[\\d,]+)(?:\\.\\d+)?(?: ?\\([+-][\\d,.]+\\))?",
            "Piggy: 1,234.5 (-12.5)", "Purse: 1,234,567", "Piggy: 950", "Purse: 1,234.5", "Purse: 423,085,776 (+5)");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern BITS = TextPattern.of(
            "sidebar.bits",
            "Bits: (?<bits>[\\d,]+)(?: \\(\\+[\\d,]+\\))?",
            "Bits: 140,965", "Bits: 500 (+25)");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern COPPER = TextPattern.of(
            "sidebar.copper",
            "(?:Brass|Copper): (?<amount>[\\d,]+)(?: \\(\\+[\\d,]+\\))?",
            "Brass: 260", "Copper: 3,416", "Copper: 3,436 (+20)");
    /**
     * Source: live recordings 2026-12-14; SkyHanni CurrencyApi.kt; VERIFIED. SkyHanni notes that Hypixel shortens
     * the number while Sowdust comes in: such a line stays unread, the exact one follows.
     */
    public static final TextPattern SOWDUST = TextPattern.of(
            "sidebar.sowdust",
            "Sowdust: (?<amount>[\\d,]+)(?: \\(\\+[\\d,]+\\))?",
            "Sowdust: 116,235,794", "Sowdust: 287,461", "Sowdust: 30,210,307");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern MOTES = TextPattern.of(
            "sidebar.motes",
            "Motes: (?<amount>(?:\\d{1,3}(?:,\\d{3}){0,4}|\\d{1,15})(?:\\.\\d+)?)(?: \\(\\+\\d[\\d,]*(?:\\.\\d+)?\\))?",
            "Motes: 137,242", "Motes: 2,868,062.5 (+10)");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern NORTH_STARS = TextPattern.of(
            "sidebar.north_stars",
            "North Stars: (?<amount>[\\d,]+)(?: \\(\\+[\\d,]+\\))?",
            "North Stars: 1,539");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern OBJECTIVE = TextPattern.of(
            "sidebar.objective",
            "(?:Objective|Quest)(?: [⬇⬆⬈⬊])?",
            "Quest", "Objective", "Objective ⬇");
    /** Source: live recording 2026-12-14; SkyHanni ScoreboardPattern.kt; VERIFIED */
    public static final TextPattern FOOTER = TextPattern.of(
            "sidebar.footer",
            "(?:www|alpha)\\.hypixel\\.net",
            "www.hypixel.net", "alpha.hypixel.net");

    /** Source: SBO World.kt; OBSERVED */
    static final TextPattern PLAIN_TITLE = TextPattern.of("sidebar.plain_title", "SKYBLOCK", "SKYBLOCK");

    public static final TextPattern GUEST_TITLE = TextPattern.of(
            "sidebar.guest_title", ".*GUEST$", "SKYBLOCK GUEST");

    private SidebarPatterns() {
    }

    public static final TextPattern FOOTER_ALPHA = TextPattern.of(
            "sidebar.footer_alpha", "alpha\\.hypixel\\.net", "alpha.hypixel.net");

    public static void register(PatternCatalog catalog) {
        catalog.observed(REFERENCE, SEGMENTS, MagmaPatterns.BOSS, MagmaPatterns.SOAKED, MagmaPatterns.MAGMAS,
                MagmaPatterns.FORMING, MagmaPatterns.HEALTH, MagmaPatterns.LAST);
        catalog.observed("SkyHanni RiftApi.kt inWestVillage",
                io.github.maltenn.skyblockultimate.api.skyblock.RiftRacePatterns.AREA);
        catalog.observed("SkyHanni ScoreboardPattern.kt footer; Feesh WorldUtils.kt readIsOnAlpha", FOOTER_ALPHA);
        catalog.add(GUEST_TITLE, io.github.maltenn.skyblockultimate.domain.text.Confidence.UNVERIFIED,
                "SkyHanni HypixelLocationApi.kt onScoreboardTitle (suffix only)");
        catalog.observed("SBO World.kt", PLAIN_TITLE);
        catalog.observed(REFERENCE, SERVER, DATE, TIME, AREA, AREA_AFTER_TIME, PROFILE_MODE,
                PURSE, BITS, COPPER, SOWDUST, MOTES, NORTH_STARS, OBJECTIVE, FOOTER);
    }
}
