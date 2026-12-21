package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class KuudraBuildPatterns {
    private KuudraBuildPatterns() {}

    private static final String NUMBER = "(?<percent>100|[0-9]{1,2})\\s*%";

    // The armor stand over the ballista during the build phase.
    /** Source: Odin KuudraUtils.kt (buildRegex); OBSERVED */
    static final TextPattern TOTAL = TextPattern.of("mob.combat.kuudra_build_total",
            "(?i)(?=.*\\b(?:build(?:ing)?|ballista)\\b).*?(?<![\\d.+-])" + NUMBER
                    + "(?:\\s*\\(?\\s*(?<helpers>\\d{1,9})\\s+players?\\s+helping\\)?)?.*",
            "Building Progress 45% (3 Players Helping)", "Ballista 100%");

    // The armor stand over each build pile, stacked with the "SNEAK + PUNCH" prompt.
    /** Source: Odin KuudraUtils.kt (progressRegex); OBSERVED */
    static final TextPattern PILE = TextPattern.of("mob.combat.kuudra_build_pile",
            "(?i)\\s*progress\\s*:?\\s*" + NUMBER + "\\s*", "PROGRESS: 45%", "Progress 7%");

    // A recording must decide whether finished stands say this or simply disappear.
    /** Source: no reference; UNVERIFIED */
    static final TextPattern DONE = TextPattern.of("mob.combat.kuudra_build_pile_done",
            "(?i)\\s*completed?!?\\s*", "COMPLETE!", "Completed");
}
