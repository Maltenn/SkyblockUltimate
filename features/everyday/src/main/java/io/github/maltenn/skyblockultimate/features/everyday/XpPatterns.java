package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class XpPatterns {
    /**
     * Source: SkyHanni TabWidget.kt (SB_LEVEL) and AdvancedPlayerList.kt (REGEX-FAIL line, the full widget header),
     * Skysoft SkyBlockLevelBar.kt (allows padding around the line); OBSERVED
     */
    static final TextPattern TAB_PROGRESS = TextPattern.of("tab.skyblock_level_progress",
            "\\s*SB Level: \\[(?<level>\\d{1,4})\\] (?<progress>\\d{1,2})(?:/(?<needed>100)(?: XP)?| XP)?\\s*",
            "SB Level: [302] 45/100 XP", "SB Level: [6] 0/100 XP",
            "SB Level: [302] 45",
            "SB Level: [302] 45/100",
            "SB Level: [419] 8/100 XP", " SB Level: [287] 24/100 XP ");
    static final List<TextPattern> ALL = List.of(TAB_PROGRESS);

    private XpPatterns() {}
}
