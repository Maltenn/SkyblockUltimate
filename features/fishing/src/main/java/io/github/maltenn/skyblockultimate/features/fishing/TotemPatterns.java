package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class TotemPatterns {
    private TotemPatterns() {}

    /** Source: SkyHanni TotemOfCorruption.kt; OBSERVED */
    public static final TextPattern NAME = TextPattern.anchored("fishing.totem.name", "Totem",
            "\\s*Totem\\s+of\\s+Corruption\\s*", "Totem of Corruption", " Totem of Corruption ");
    /** Source: SkyHanni TotemOfCorruption.kt; OBSERVED */
    public static final TextPattern REMAINING = TextPattern.of("fishing.totem.remaining",
            "(?i)\\s*(?:(?:Time Left|Remaining|Time Remaining)\\s*:\\s*)?"
                    + "(?=\\d)(?:(?<minutes>\\d+)m\\s*)?(?:(?<seconds>\\d+)s)?(?:\\s+(?:remaining|left))?\\s*",
            "Remaining: 2m 30s", "Remaining: 5s", "2m 05s", "38s", "Time Remaining: 1m 42s", "2m left");
    /** Source: SkyHanni TotemOfCorruption.kt; OBSERVED */
    public static final TextPattern OWNER = TextPattern.of("fishing.totem.owner",
            "(?i)\\s*(?:Owner|Placed by)\\s*:\\s*(?:\\[[^\\]]{1,20}] )?(?<owner>\\w{1,16})\\s*",
            "Owner: hannibal2", "Owner: Alex", " Placed by: River_7 ");

    public static final List<TextPattern> ALL = List.of(NAME, REMAINING, OWNER);
}
