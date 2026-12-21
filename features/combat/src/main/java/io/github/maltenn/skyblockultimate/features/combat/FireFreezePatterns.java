package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class FireFreezePatterns {
    // Ability name in the "-500 Mana (Freeze)" action bar. SkyHanni detects the cast by sound and SBO by
    // item use, so no reference reads this text; the cast starts on item use here and this only confirms it.
    /** Source: no reference; UNVERIFIED */
    static final TextPattern FREEZE = TextPattern.of("action.combat.fire_freeze",
            "(?i)\\bfreeze\\b", "Freeze");

    private FireFreezePatterns() {}

    /** Source: Skyblocker FireFreezeStaffTimer.java (chat equals), SkyHanni MobFinder.kt; OBSERVED */
    static final TextPattern PROFESSOR = TextPattern.anchored("chat.combat.fire_freeze_professor",
            "[BOSS] The Professor:",
            "^\\[BOSS\\] The Professor: Oh\\? You found my Guardians' one weakness\\?$",
            "[BOSS] The Professor: Oh? You found my Guardians' one weakness?");
}
