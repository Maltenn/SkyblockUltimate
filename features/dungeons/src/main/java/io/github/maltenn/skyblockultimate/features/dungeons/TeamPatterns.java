package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class TeamPatterns {
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED */
    static final TextPattern TEAMMATE = TextPattern.of("sidebar.dungeon.teammate",
            "\\[(?<letter>[A-Za-z])]\\s{1,8}(?<name>\\w{1,16})(?:\\s{1,8}(?:"
                    + "(?<health>\\d[\\d,]{0,19}(?:\\.\\d{1,6})?[kKmM]?)❤?|"
                    + "\\[Lvl?(?<level>\\d{1,3})?]?|(?<dead>DEAD)))?",
            "[H] Eisengolem [Lv48]", "[M] 04032006 7,361❤", "[H] Philipul 769❤",
            "[A] Professional 19,504", "[B] AmoHaviju 13,746❤", "[T] Shadow_Sphin 22,595",
            "[B] Juniper 19,625❤", "[A] Frost_9 [Lv36]", "[T] Dusk DEAD");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern REVIVED = TextPattern.anchored("chat.dungeon.revived", "revived",
            "\\s{0,12}❣?\\s{0,8}(?<player>\\w{1,16}) (?:was|were|has been) revived"
                    + "(?: by (?<by>\\w{1,16})\\b)?(?: [^\\r\\n]{1,120})?[.!]?",
            " ❣ Frost_9 was revived by Juniper!", "You were revived!", "Dusk has been revived.");
    /**
     * Source: Skyblocker DungeonsTabPlaceholder.java (captured " Ultimate: N/A" line), DungeonPlayerWidget.java
     * (reads the text after the colon); OBSERVED for the label. "Ult Cooldown:" is the old guess, kept as
     * a fallback. READY and seconds: no reference.
     */
    static final TextPattern ULT = TextPattern.of("tab.dungeon.ult_cooldown",
            "(?i)\\s{0,12}(?:Ultimate|Ult Cooldown):\\s{0,6}(?:[A-Za-z' ]{1,32}? )?(?<value>READY|N/A|\\d{1,4}s)",
            " Ultimate: N/A", " Ultimate: READY", "Ultimate: 17s", " Ult Cooldown: READY");
    /**
     * Source: Skyblocker DungeonsTabPlaceholder.java (captured " Revive Stones: 0" line); OBSERVED.
     * "Revives:" is the old guess, kept as a fallback.
     */
    static final TextPattern STONES = TextPattern.of("tab.dungeon.revive_stones",
            "\\s{0,12}(?:Revive Stones|Revives):\\s{0,6}(?<count>\\d{1,3})", " Revive Stones: 0", "Revive Stones: 2",
            " Revives: 1");
    static final List<TextPattern> ALL = List.of(TEAMMATE, REVIVED, ULT, STONES);

    private TeamPatterns() {}
}
