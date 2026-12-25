package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CreatureRoutePatterns {
    private CreatureRoutePatterns() {}

    /** Source: Feesh PuddleJumperTimerAlert.kt names both tags in a comment and does not read them; UNVERIFIED */
    static final TextPattern HOP = TextPattern.of("mob.fishing.puddle_hop", "(?i)^\\s*RIBBIT\\s*$", "RIBBIT");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern WAIT = TextPattern.of("mob.fishing.puddle_wait",
            "(?i)^\\s*COME AND GET ME!\\s*$", "COME AND GET ME!");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern LAST = TextPattern.anchored("chat.fishing.puddle_last_hook", "Wow!",
            "^\\s*Wow! You caught me!\\s*$", "Wow! You caught me!");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern PERFECT = TextPattern.anchored("chat.fishing.puddle_perfect", "Wow!",
            "^\\s*Wow! You['’]re a master jumper! Here['’]s a bonus; on me!\\s*$",
            "Wow! You're a master jumper! Here's a bonus; on me!");

    static final List<TextPattern> ALL = List.of(HOP, WAIT, LAST, PERFECT);
}
