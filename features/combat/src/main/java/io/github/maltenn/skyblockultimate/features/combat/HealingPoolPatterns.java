package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class HealingPoolPatterns {
    /** Source: SkyHanni GeorgeHelper.kt (Frost), SkyHanni-REPO constants/Slayer.json (all three ids); OBSERVED */
    static final TextPattern WISP = TextPattern.of("pet.combat.extinguish_wisp",
            "(?i)(?:\\[Lvl\\s*\\d+\\]\\s*)?(?:\\[\\d+✦\\]\\s*)?✦?\\s*(?:Frost|Glacial|Subzero) Wisp\\s*✦?",
            "Frost Wisp", "Glacial Wisp", "Subzero Wisp");

    private HealingPoolPatterns() {}
}
