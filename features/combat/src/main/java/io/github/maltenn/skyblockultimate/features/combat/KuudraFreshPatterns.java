package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class KuudraFreshPatterns {
    private KuudraFreshPatterns() {}

    /** Source: Odin KuudraUtils.kt and FreshTools.kt ownFreshRegex; OBSERVED */
    static final TextPattern SELF = TextPattern.anchored("chat.combat.kuudra_fresh_self", "Your Fresh",
            "^Your Fresh Tools Perk bonus doubles your building speed for the next (?<seconds>\\d{1,2}) seconds?!$",
            "Your Fresh Tools Perk bonus doubles your building speed for the next 10 seconds!");

    /** Source: Odin KuudraUtils.kt partyFreshRegex; OBSERVED. Also accepts mixed case,
     * an optional final exclamation mark and a profile symbol after the name. */
    static final TextPattern PARTY = TextPattern.anchored("chat.combat.kuudra_fresh_party", "Party > ",
            "^Party > (?:\\[[^\\]]*])? ?(?<player>\\w{1,16})(?: ?[\\p{S}ቾ])?: (?i:fresh)!?$",
            "Party > [MVP+] Alex: FRESH", "Party > Alex: FRESH", "Party > [VIP]Alex: FRESH",
            "Party > [MVP++] Alex ✦: FRESH", "Party > [MVP+] Alex ቾ: FRESH", "Party > Alex: Fresh!");
}
