package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class LevelBarPatterns {
    /** Source: SkyHanni SkyBlockXPApi.kt; OBSERVED */
    static final TextPattern LEVEL = TextPattern.of("menu.skyblock_level_bar.level",
            "^(?=Your SkyBlock Level: \\[\\d+\\]$|Level \\d+$)\\D+(?<level>\\d{1,4})\\]?$",
            "Your SkyBlock Level: [287]", "Level 302");
    /** Source: SkyHanni SkyBlockXPApi.kt; OBSERVED */
    static final TextPattern XP = TextPattern.of("menu.skyblock_level_bar.xp",
            "^[ \\p{Pd}\\u2500-\\u259f]*(?<xp>\\d{1,2})/100 XP$",
            "        24/100 XP", "---------- 45/100 XP",
            "                          24/100 XP");
    static final List<TextPattern> ALL = List.of(LEVEL, XP);

    private LevelBarPatterns() {}
}
