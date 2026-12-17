package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified until a full party run is recorded. */
final class TeamPatterns {
    static final TextPattern TEAMMATE = TextPattern.of("sidebar.dungeon.teammate",
            "\\[(?<letter>[A-Za-z])]\\s{1,8}(?<name>\\w{1,16})(?:\\s{1,8}(?:"
                    + "(?<health>\\d[\\d,]{0,19}(?:\\.\\d{1,6})?[kKmM]?)❤?|"
                    + "\\[Lvl?(?<level>\\d{1,3})]|(?<dead>DEAD)))?",
            "[B] Juniper 19,625❤", "[A] Frost_9 [Lv36]", "[T] Dusk DEAD");
    static final TextPattern REVIVED = TextPattern.anchored("chat.dungeon.revived", "revived",
            "\\s{0,12}❣?\\s{0,8}(?<player>\\w{1,16}) (?:was|were|has been) revived"
                    + "(?: by (?<by>\\w{1,16})\\b)?(?: [^\\r\\n]{1,120})?[.!]?",
            " ❣ Frost_9 was revived by Juniper!", "You were revived!", "Dusk has been revived.");
    static final TextPattern ULT = TextPattern.of("tab.dungeon.ult_cooldown",
            "(?i)\\s{0,12}Ult Cooldown:\\s{0,6}(?<value>READY|\\d{1,4}s)",
            " Ult Cooldown: READY", "Ult Cooldown: 17s");
    static final TextPattern STONES = TextPattern.of("tab.dungeon.revive_stones",
            "\\s{0,12}Revives:\\s{0,6}(?<count>\\d{1,3})", " Revives: 1", "Revives: 0");
    static final List<TextPattern> ALL = List.of(TEAMMATE, REVIVED, ULT, STONES);

    private TeamPatterns() {}
}
