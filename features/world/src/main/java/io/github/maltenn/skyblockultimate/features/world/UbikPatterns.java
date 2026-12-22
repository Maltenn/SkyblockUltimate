package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class UbikPatterns {
    /** Source: SkyHanni UbikReminder.kt inventory; OBSERVED */
    static final TextPattern MENU = TextPattern.of("menu.rift.ubik", "Split or Steal", "Split or Steal");

    /** Source: SkyHanni UbikReminder.kt cooldown; OBSERVED */
    static final TextPattern WAIT = TextPattern.anchored("chat.rift.ubik_wait", "SPLIT! You need to wait",
            "SPLIT! You need to wait (?=[0-9])(?:(?<hours>[0-9]{1,6})h )?"
                    + "(?:(?<minutes>[0-9]{1,6})m )?(?:(?<seconds>[0-9]{1,6})s )?before you can play again\\.",
            "SPLIT! You need to wait 1h 23m 45s before you can play again.",
            "SPLIT! You need to wait 1h 23m before you can play again.",
            "SPLIT! You need to wait 12m 34s before you can play again.",
            "SPLIT! You need to wait 12m before you can play again.",
            "SPLIT! You need to wait 12s before you can play again.");

    static final List<TextPattern> ALL = List.of(MENU, WAIT);

    static long seconds(TextMatch match) {
        return unit(match, "hours") * 3600 + unit(match, "minutes") * 60 + unit(match, "seconds");
    }

    private static long unit(TextMatch match, String name) {
        return match.group(name) == null ? 0 : match.number(name);
    }

    private UbikPatterns() {}
}
