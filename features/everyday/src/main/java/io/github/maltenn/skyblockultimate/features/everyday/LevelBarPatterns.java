package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class LevelBarPatterns {
    /**
     * Source: SkyHanni SkyBlockXPApi.kt (level REGEX-TEST) and ItemDisplayOverlayFeatures.kt REGEX-TEST; OBSERVED.
     * "Level 302" is a defensive variant nobody has captured. "Your level: 399" is the ranking icon of the
     * SkyBlock Leveling menu (live recording 2026-12-14; VERIFIED).
     */
    static final TextPattern LEVEL = TextPattern.of("menu.skyblock_level_bar.level",
            "^(?=Your SkyBlock Level: \\[\\d+\\]$|Level \\d+$|Your level: \\d+$)\\D+(?<level>\\d{1,4})\\]?$",
            "Your SkyBlock Level: [287]", "Level 302", "Your level: 399",
            "Your SkyBlock Level: [156]", "Your SkyBlock Level: [399]");
    /** Source: SkyHanni SkyBlockXPApi.kt (xp REGEX-TEST, strikethrough padding stripped); OBSERVED */
    static final TextPattern XP = TextPattern.of("menu.skyblock_level_bar.xp",
            "^[ \\p{Pd}\\u2500-\\u259f]*(?<xp>\\d{1,2})/100 XP$",
            "        24/100 XP", "---------- 45/100 XP",
            "                          24/100 XP");
    static final List<TextPattern> ALL = List.of(LEVEL, XP);

    private LevelBarPatterns() {}
}
