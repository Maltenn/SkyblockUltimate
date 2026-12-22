package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.TabSectionPatterns.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.tab.TabPatterns;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class TabSectionPatternsTest {
    @Test
    void catalogue() {
        check(TabPatterns.KNOWN_WIDGET, "SkyHanni MiningEventsApi.kt", "Ends in");
        check(TabPatterns.INFO_HEADER, "SkyHanni TabWidget.kt", "Info: x");
        check(CONTINUATION, "Skyblocker PlayerListManager.java, SkyHanni ScoreboardPattern.kt eventtime",
                "Ends soon");
        check(EMPTY_VALUE, "SkyHanni TabWidget.kt FULL_TRAPS and MiningEventsApi.kt",
                "Nonexistent", "None left");
        check(NEVER, "SkyHanni TabWidget.kt ADVERTISEMENT",
                "Good to know");
        check(HEADER_COUNT, "SkyHanni TabWidget.kt ACTIVE_EFFECTS, VISITORS, DUNGEON_PUZZLE, DRAGON",
                "Skills: 55.3");
        check(KEY_VALUE, "Skyblocker CommsWidget.java and ForgeWidget.java, SkyHanni HotmData.kt",
                "Dragon spawned!", "2) LOCKED", "12:30pm");
        check(PROGRESS, "Skyblocker CommsWidget.java and SkyHanni TabWidget.kt PEST_TRAPS",
                "55.3", "25M / 3.4M", "DONE");
        check(GROUP_PROFILE, "SkyHanni TabWidget.kt and TabWidgetDisplay.kt FULL_PROFILE_WIDGET",
                "Profile Viewer");
        check(GROUP_TRAPS, "SkyHanni TabWidget.kt and TabWidgetDisplay.kt PEST_TRAPS",
                "Shard Traps");
        check(GROUP_PET, "SkyHanni TabWidget.kt and TabWidgetDisplay.kt PET_TRAINING",
                "Pets");
        check(GROUP_AREA, "SkyHanni TabWidget.kt and TabWidgetDisplay.kt AREA, SERVER",
                "Area Boss");
        check(GROUP_DUNGEON_PARTY, "Skyblocker DungeonPlayerWidget.java",
                "Dungeon Player 6", "Dungeon Stats");
    }

    private void check(TextPattern pattern, String source, String... misses) {
        var catalog = new PatternCatalog();
        catalog.observed(source, pattern);
        var regex = catalog.compiled(pattern);
        for (String example : pattern.examples()) assertTrue(regex.matcher(example).matches(), example);
        for (String miss : misses) assertFalse(regex.matcher(miss).matches(), miss);
    }
}
