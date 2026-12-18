package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class DragonPatterns {
    private DragonPatterns() {}

    private static final String PLACEMENT = " placed a Summoning Eye! "
            + "(?:Brace yourselves! (?=\\(8/8\\)))?\\((?<eyes>[1-8])/8\\)\\s*";

    /** Source: SkyHanni DragonFeatures.kt (eye.placed.you), SBO PartyEventHints.kt; OBSERVED */
    static final TextPattern MINE = TextPattern.anchored("chat.combat.dragon_eye_mine", "placed a Summoning Eye",
            "\\s*☬ You" + PLACEMENT,
            "☬ You placed a Summoning Eye! (2/8)", "☬ You placed a Summoning Eye! Brace yourselves! (8/8)");

    /** Source: SkyHanni DragonFeatures.kt (eye.removed.you); OBSERVED */
    static final TextPattern RECOVERED = TextPattern.anchored("chat.combat.dragon_eye_recovered",
            "recovered a Summoning Eye", "\\s*You recovered a Summoning Eye!\\s*", "You recovered a Summoning Eye!");

    /** Source: no reference reads other players' names (SkyHanni and SBO read "You" only); UNVERIFIED */
    static final TextPattern OTHER = TextPattern.anchored("chat.combat.dragon_eye_other", "placed a Summoning Eye",
            "\\s*☬ (?:\\[[^\\]]{1,16}] )*(?!You )(?<player>\\w{1,22})" + PLACEMENT,
            "☬ Alex placed a Summoning Eye! (6/8)", "☬ [MVP+] Alex placed a Summoning Eye! (3/8)",
            "☬ Steve_42 placed a Summoning Eye! Brace yourselves! (8/8)");

    static final List<TextPattern> ALL = List.of(MINE, RECOVERED, OTHER);
}
