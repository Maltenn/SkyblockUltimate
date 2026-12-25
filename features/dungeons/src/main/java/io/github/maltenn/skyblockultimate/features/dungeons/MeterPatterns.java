package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class MeterPatterns {
    /** Source: SkyHanni RngMeterInventory.kt; OBSERVED */
    static final TextPattern OVERVIEW = TextPattern.of("menu.dungeon.meter", "Catacombs RNG Meter",
            "Catacombs RNG Meter");
    /** Source: SkyHanni RngMeterInventory.kt; OBSERVED (" RNG Meter" also in our recording of a slayer meter) */
    static final TextPattern TITLE = TextPattern.of("menu.dungeon.meter_title", "(?<prefix>.+) RNG Meter",
            "Catacombs RNG Meter");
    /** Source: SkyHanni RngMeterInventory.kt; OBSERVED */
    static final TextPattern ICON = TextPattern.of("menu.dungeon.meter_icon", "RNG Meter", "RNG Meter");
    /** Source: SkyHanni RngMeterInventory.kt; OBSERVED */
    static final TextPattern FLOOR = TextPattern.of("menu.dungeon.meter_floor", "Catacombs \\((?<floor>[FM][1-7])\\)",
            "Catacombs (F1)", "Catacombs (M7)");
    /** Source: SkyHanni RngMeterInventory.kt; OBSERVED */
    static final TextPattern EMPTY = TextPattern.of("menu.dungeon.meter_empty", ".*You don't have an RNG drop\\b.*",
            "You don't have an RNG drop", "You don't have an RNG drop selected.");
    /** Source: SkyHanni RngMeterInventory.kt; OBSERVED (also in our recording of a slayer meter) */
    static final TextPattern SELECTED = TextPattern.of("menu.dungeon.meter_selected",
            "(?!.*\\bNOT SELECTED\\b).*\\bSELECTED\\b.*", "SELECTED", "▶ SELECTED!");

    /** Source: our recording of a slayer meter, whose icons name the drop on the next line; no reference for the Catacombs */
    static final TextPattern HEADER = TextPattern.of("menu.dungeon.meter_header", "Selected Drop:?", "Selected Drop");

    /** Source: no reference (the prefix of the individual floor menu); UNVERIFIED */
    static final TextPattern DETAIL = TextPattern.of("menu.dungeon.meter_detail",
            "(?:Catacombs )?(?:(?<floor>[FM][1-7])|\\((?<wrapped>[FM][1-7])\\))|Catacombs - Floor (?<number>[1-7])",
            "Catacombs (F1)", "M7", "Catacombs - Floor 1");

    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kKmM]?";
    /** Source: SkyHanni TestCopyRngMeterValues.kt (drops that are not selected); OBSERVED */
    static final TextPattern SCORE = TextPattern.of("menu.dungeon.meter_score",
            "Dungeon Score: (?<score>" + NUMBER + ")\\s*/\\s*(?<goal>" + NUMBER + ")",
            "Dungeon Score: 489,850/75,000", "Dungeon Score: 1.5k/2M");
    /**
     * Source: our recording of a slayer meter. The selected drop has no "Slayer XP:" line there, only "Progress: 10.5%"
     * and then this padded pair. No reference for the Catacombs.
     */
    static final TextPattern PROGRESS = TextPattern.of("menu.dungeon.meter_progress",
            "\\s*(?<score>" + NUMBER + ")/(?<goal>" + NUMBER + ")\\s*",
            "                           12,345/75,000", "1,234,567/25M");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern STORED = TextPattern.of("menu.dungeon.meter_stored",
            "(?:Stored (?:Dungeon )?Score|Dungeon Score): (?<score>" + NUMBER + ")", "Stored Score: 1,234");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt queued; OBSERVED. The master form is UNVERIFIED. */
    static final TextPattern QUEUE = TextPattern.of("sidebar.dungeon.meter_queue",
            "Queued: (?<master>MM )?The Catacombs", "Queued: The Catacombs");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt queuetier; OBSERVED */
    static final TextPattern TIER = TextPattern.of("sidebar.dungeon.meter_tier",
            "(?:Tier: )?Floor (?<tier>[IV]+)", "Tier: Floor VI", "Floor I");

    /** Source: SkyHanni DungeonsAchievements.kt; OBSERVED */
    static final TextPattern RESELECT = TextPattern.anchored("chat.dungeon.meter_reselect", "RNG METER!",
            "^RNG METER! Reselected the (?<drop>.+) for Catacombs - Floor (?<number>[1-7])!"
                    + " CLICK HERE to select a new drop!$",
            "RNG METER! Reselected the Enchanted Book (Rejuvenate I) for Catacombs - Floor 1!"
                    + " CLICK HERE to select a new drop!");

    private MeterPatterns() {}
}
