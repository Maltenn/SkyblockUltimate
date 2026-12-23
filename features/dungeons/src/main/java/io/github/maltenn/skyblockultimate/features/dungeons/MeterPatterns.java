package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class MeterPatterns {
    // SkyHanni RngMeterInventory.kt (plain menu text).
    static final TextPattern OVERVIEW = TextPattern.of("menu.dungeon.meter", "Catacombs RNG Meter",
            "Catacombs RNG Meter");
    static final TextPattern TITLE = TextPattern.of("menu.dungeon.meter_title", "(?<prefix>.+) RNG Meter",
            "Catacombs RNG Meter");
    static final TextPattern ICON = TextPattern.of("menu.dungeon.meter_icon", "RNG Meter", "RNG Meter");
    static final TextPattern FLOOR = TextPattern.of("menu.dungeon.meter_floor", "Catacombs \\((?<floor>[FM][1-7])\\)",
            "Catacombs (F1)", "Catacombs (M7)");
    static final TextPattern EMPTY = TextPattern.of("menu.dungeon.meter_empty", ".*You don't have an RNG drop\\b.*",
            "You don't have an RNG drop", "You don't have an RNG drop selected.");
    static final TextPattern SELECTED = TextPattern.of("menu.dungeon.meter_selected",
            "(?!.*\\bNOT SELECTED\\b).*\\bSELECTED\\b.*", "SELECTED", "▶ SELECTED!");

    // No reference spells out the prefix of the individual floor menu.
    static final TextPattern DETAIL = TextPattern.of("menu.dungeon.meter_detail",
            "(?:Catacombs )?(?:(?<floor>[FM][1-7])|\\((?<wrapped>[FM][1-7])\\))|Catacombs - Floor (?<number>[1-7])",
            "Catacombs (F1)", "M7", "Catacombs - Floor 1");

    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kKmM]?";
    // SkyHanni TestCopyRngMeterValues.kt
    static final TextPattern SCORE = TextPattern.of("menu.dungeon.meter_score",
            "Dungeon Score: (?<score>" + NUMBER + ")\\s*/\\s*(?<goal>" + NUMBER + ")",
            "Dungeon Score: 489,850/75,000", "Dungeon Score: 1.5k/2M");
    static final TextPattern STORED = TextPattern.of("menu.dungeon.meter_stored",
            "(?:Stored (?:Dungeon )?Score|Dungeon Score): (?<score>" + NUMBER + ")", "Stored Score: 1,234");

    // SkyHanni ScoreboardPattern.kt and Odin DungeonQueue.kt
    static final TextPattern QUEUE = TextPattern.of("sidebar.dungeon.meter_queue",
            "Queued: (?<master>MM )?The Catacombs", "Queued: The Catacombs");
    static final TextPattern TIER = TextPattern.of("sidebar.dungeon.meter_tier",
            "(?:Tier: )?Floor (?<tier>[IV]+)", "Tier: Floor VI", "Floor I");

    // SkyHanni DungeonsAchievements.kt
    static final TextPattern RESELECT = TextPattern.anchored("chat.dungeon.meter_reselect", "RNG METER!",
            "^RNG METER! Reselected the (?<drop>.+) for Catacombs - Floor (?<number>[1-7])!"
                    + " CLICK HERE to select a new drop!$",
            "RNG METER! Reselected the Enchanted Book (Rejuvenate I) for Catacombs - Floor 1!"
                    + " CLICK HERE to select a new drop!");

    private MeterPatterns() {}
}
