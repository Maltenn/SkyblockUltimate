package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class KuudraPrePatterns {
    private KuudraPrePatterns() {}

    /** Source: Odin KuudraUtils.kt (phase 1), SupplyHelper.kt (runStartRegex); OBSERVED */
    static final TextPattern START = TextPattern.of("chat.combat.kuudra_run_start",
            "Okay adventurers, I will go and fish up Kuudra!?", "Okay adventurers, I will go and fish up Kuudra!");
    /** Source: Odin NoPre.kt (preRegex); OBSERVED */
    static final TextPattern WINDOW = TextPattern.of("chat.combat.kuudra_pre_window",
            "Head over to the main platform, I will join you when I get a bite!?",
            "Head over to the main platform, I will join you when I get a bite!");
    /** Source: Odin NoPre.kt (startRegex); OBSERVED */
    static final TextPattern FELL = TextPattern.of("chat.combat.kuudra_crates_fell", "Not again!?", "Not again!");
    /** Source: Odin NoPre.kt (partyRegex); OBSERVED. Also accepts a trailing rank symbol,
     * mixed case, spaced X Cannon and no final exclamation mark. */
    static final TextPattern CALL = TextPattern.anchored("chat.combat.kuudra_no_pre", "Party > ",
            "^Party > (?:\\[[^\\]]*])? ?\\w{1,16}(?: ?[\\p{S}ቾ])?: (?i:no ?"
                    + "(?<spot>triangle|x(?: ?cannon)?|equals|slash|shop|square))!?$",
            "Party > [MVP+] Alex: No Triangle!", "Party > Alex: NoShop!", "Party > [VIP] Alex: No xCannon!",
            "Party > Alex: No X!", "Party > [MVP++] Alex: No Equals!", "Party > Alex: No Slash!",
            "Party > Alex: No Square!", "Party > Alex ✦: No Shop!", "Party > [VIP]Alex: nO X Cannon",
            "Party > Alex ቾ: No Slash!");
}
