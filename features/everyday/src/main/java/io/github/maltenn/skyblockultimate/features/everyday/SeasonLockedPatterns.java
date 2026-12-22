package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SeasonLockedPatterns {
    /** Source: SkyHanni SeasonLockedChat.kt event.timing.season.locked; OBSERVED */
    static final TextPattern LOCKED = TextPattern.anchored("chat.season_locked", "is only available during",
            "^ *(?<name>[^:>]+?) is only available during the season of "
                    + "(?<season>(?:Early |Late )?(?:Spring|Summer|Autumn|Winter))! *$",
            "Jerry's Workshop is only available during the season of Late Winter!");

    static final List<TextPattern> ALL = List.of(LOCKED);

    private SeasonLockedPatterns() {}
}
