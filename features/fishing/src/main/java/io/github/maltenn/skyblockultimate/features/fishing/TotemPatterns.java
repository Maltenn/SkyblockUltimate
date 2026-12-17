package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified armour-stand text. Keep these local until a placement has been recorded. */
public final class TotemPatterns {
    private TotemPatterns() {}

    public static final TextPattern NAME = TextPattern.of("fishing.totem.name",
            "\\s*Totem\\s+of\\s+Corruption\\s*", "Totem of Corruption", " Totem of Corruption ");
    public static final TextPattern REMAINING = TextPattern.of("fishing.totem.remaining",
            "(?i)\\s*(?:(?:Time Left|Remaining|Time Remaining)\\s*:\\s*)?"
                    + "(?=\\d)(?:(?<minutes>\\d+)m\\s*)?(?:(?<seconds>\\d+)s)?(?:\\s+(?:remaining|left))?\\s*",
            "2m 05s", "38s", "Time Remaining: 1m 42s", "2m left");
    public static final TextPattern OWNER = TextPattern.of("fishing.totem.owner",
            "(?i)\\s*(?:Owner|Placed by)\\s*:\\s*(?<owner>\\w{1,16})\\s*",
            "Owner: Alex", " Placed by: River_7 ");

    public static final List<TextPattern> ALL = List.of(NAME, REMAINING, OWNER);
}
