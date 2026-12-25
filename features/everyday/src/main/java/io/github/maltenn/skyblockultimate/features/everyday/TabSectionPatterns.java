package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class TabSectionPatterns {
    private TabSectionPatterns() {}

    /** Source: live recording of the tab list ("Ends In: 29h"), Skyblocker PlayerListManager.java; VERIFIED */
    static final TextPattern CONTINUATION = TextPattern.of(
            "tab.section.continuation", "(?i:Ends in): .+",
            "Ends in: 5m 30s", "Ends In: 27h");

    /** Source: SkyHanni TabWidget.kt FULL_TRAPS and MiningEventsApi.kt; OBSERVED */
    static final TextPattern EMPTY_VALUE = TextPattern.of(
            "tab.section.empty_value", "None|Not announced",
            "None", "Not announced");

    /** Source: SkyHanni TabWidget.kt ADVERTISEMENT; OBSERVED */
    static final TextPattern NEVER = TextPattern.of(
            "tab.section.never", "Advertisement",
            "Advertisement");

    /** Source: live recording ("Fire Sales: (2)"), SkyHanni TabWidget.kt ACTIVE_EFFECTS, VISITORS, DUNGEON_PUZZLE, DRAGON; VERIFIED */
    static final TextPattern HEADER_COUNT = TextPattern.of(
            "tab.section.header_count", "[^:]+?(?::)? \\((?<chip>[^()]+)\\)",
            "Active Effects: (2)", "Visitors: (3)", "Puzzles: (5)", "Dragon: (Superior)", "Party (4)");

    /** Source: live recording ("Bank: 25M / 3.4M"), Skyblocker CommsWidget.java and ForgeWidget.java; VERIFIED */
    static final TextPattern KEY_VALUE = TextPattern.of(
            "tab.section.key_value", "(?<label>[^:]+): +(?<value>.+)",
            "Goblin Slayer: 40%", "Mithril: 99,918", "Bank: 25M / 3.4M", "1) Refined Diamond: 2h 5m", "Strength: 123");

    /** Source: Skyblocker CommsWidget.java and SkyHanni TabWidget.kt PEST_TRAPS; OBSERVED */
    static final TextPattern PROGRESS = TextPattern.of(
            "tab.section.progress", "(?<percent>\\d+(?:\\.\\d+)?)%|(?<done>\\d[\\d,]*)/(?<total>\\d[\\d,]*)",
            "40%", "100%", "2/3", "640/2,000", "2.5%");

    /** Source: SkyHanni TabWidget.kt and TabWidgetDisplay.kt FULL_PROFILE_WIDGET; OBSERVED */
    static final TextPattern GROUP_PROFILE = TextPattern.of(
            "tab.section.group_profile", "Profile|SB Level|Bank|Interest|Soulflow|Fairy Souls|Gems",
            "Profile", "SB Level", "Bank", "Interest", "Soulflow", "Fairy Souls", "Gems");

    /** Source: SkyHanni TabWidget.kt and TabWidgetDisplay.kt PEST_TRAPS; OBSERVED */
    static final TextPattern GROUP_TRAPS = TextPattern.of(
            "tab.section.group_traps", "Pest Traps|Full Traps|No Bait",
            "Pest Traps", "Full Traps", "No Bait");

    /** Source: SkyHanni TabWidget.kt and TabWidgetDisplay.kt PET_TRAINING; OBSERVED */
    static final TextPattern GROUP_PET = TextPattern.of(
            "tab.section.group_pet", "Pet|Pet Training|Pet Sitter|Kat",
            "Pet", "Pet Training", "Pet Sitter", "Kat");

    /** Source: SkyHanni TabWidget.kt and TabWidgetDisplay.kt AREA, SERVER; OBSERVED */
    static final TextPattern GROUP_AREA = TextPattern.of(
            "tab.section.group_area", "Area|Dungeon|Server",
            "Area", "Dungeon", "Server");

    /**
     * Source: no reference; UNVERIFIED. Skyblocker uses this name inside its own code (PlayerListManager.java); the
     * server sends "Party (4)" with the players below it, which is its own section. So this group rests.
     */
    static final TextPattern GROUP_DUNGEON_PARTY = TextPattern.of(
            "tab.section.group_dungeon_party", "Dungeon Player [1-5]",
            "Dungeon Player 1", "Dungeon Player 2", "Dungeon Player 3", "Dungeon Player 4", "Dungeon Player 5");
}
