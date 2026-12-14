package io.github.maltenn.skyblockultimate.domain.sidebar;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.LiveEvidence;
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
    private static final String REFERENCE = "reference-mod pattern tests";

    public static final TextPattern SERVER = TextPattern.of(
            "sidebar.server",
            "(?<date>\\d{1,2}/\\d{1,2}/\\d{2}) (?<server>[mM]\\w+)",
            "12/14/26 m1A", "11/15/24 m10DH", "01/02/27 M24B");
    public static final TextPattern DATE = TextPattern.of(
            "sidebar.date",
            "(?<season>(?:Early |Late )?(?:Spring|Summer|Autumn|Winter)) (?<day>\\d{1,2})(?:st|nd|rd|th)",
            "Late Winter 14th", "Early Spring 13th", "Summer 1st", "Autumn 22nd", "Spring 3rd");
    public static final TextPattern TIME = TextPattern.of(
            "sidebar.time",
            "(?<time>\\d{1,2}:\\d{2} ?(?:am|pm))(?: [☀☽])?",
            "8:50am", "5:50am ☽", "10:40pm ☀");
    public static final TextPattern AREA = TextPattern.of(
            "sidebar.area",
            "[⏣ф] (?<area>.+)",
            "⏣ Village", "ф Wizard Tower", "⏣ Your Island");
    /**
     * The area line as Hypixel sends it since late 2026: the location icon is no longer a text
     * character, so the line is just the name ("Your Island", "Plot - 12", "The Garden x8" with a
     * pest count). Only the line right after the time is read this way.
     */
    public static final TextPattern AREA_AFTER_TIME = TextPattern.of(
            "sidebar.area_after_time",
            "(?<area>[A-Z][^:]*?)(?: +x\\d+)?",
            "Your Island", "Village", "Plot - 12", "The Garden  x8", "Crimson Isle");
    public static final TextPattern PROFILE_MODE = TextPattern.of(
            "sidebar.profile_mode",
            "(?:[♲☀Ⓑ] (?<mode>Ironman|Stranded|Bingo)|SKYBLOCK ♲)",
            "♲ Ironman", "☀ Stranded", "Ⓑ Bingo");
    public static final TextPattern PURSE = TextPattern.of(
            "sidebar.purse",
            "(?:Purse|Piggy): (?<coins>[\\d,]+)(?:\\.\\d+)?(?: \\(\\+[\\d,.]+\\))?",
            "Purse: 1,234,567", "Piggy: 950", "Purse: 1,234.5", "Purse: 423,085,776 (+5)");
    public static final TextPattern BITS = TextPattern.of(
            "sidebar.bits",
            "Bits: (?<bits>[\\d,]+)(?: \\(\\+[\\d,]+\\))?",
            "Bits: 140,965", "Bits: 500 (+25)");
    public static final TextPattern COPPER = TextPattern.of(
            "sidebar.copper",
            "(?:Brass|Copper): (?<amount>[\\d,]+)(?: \\(\\+[\\d,]+\\))?",
            "Brass: 260", "Copper: 3,416", "Copper: 3,436 (+20)");
    public static final TextPattern MOTES = TextPattern.of(
            "sidebar.motes",
            "Motes: (?<amount>(?:\\d{1,3}(?:,\\d{3}){0,4}|\\d{1,15})(?:\\.\\d+)?)(?: \\(\\+\\d[\\d,]*(?:\\.\\d+)?\\))?",
            "Motes: 137,242", "Motes: 2,868,062.5 (+10)");
    public static final TextPattern NORTH_STARS = TextPattern.of(
            "sidebar.north_stars",
            "North Stars: (?<amount>[\\d,]+)(?: \\(\\+[\\d,]+\\))?",
            "North Stars: 1,539");
    public static final TextPattern OBJECTIVE = TextPattern.of(
            "sidebar.objective",
            "Objective(?: [⬇⬆⬈⬊])?",
            "Objective", "Objective ⬇");
    public static final TextPattern FOOTER = TextPattern.of(
            "sidebar.footer",
            "(?:www|alpha)\\.hypixel\\.net",
            "www.hypixel.net", "alpha.hypixel.net");

    private SidebarPatterns() {
    }

    public static void register(PatternCatalog catalog) {
        for (TextPattern pattern : new TextPattern[] {
                SERVER, DATE, TIME, AREA, AREA_AFTER_TIME, PROFILE_MODE, PURSE, BITS, COPPER, MOTES, NORTH_STARS, OBJECTIVE, FOOTER}) {
            String key = pattern.key().value();
            catalog.add(pattern, LiveEvidence.confidence(key, Confidence.OBSERVED), LiveEvidence.source(key, REFERENCE));
        }
    }
}
